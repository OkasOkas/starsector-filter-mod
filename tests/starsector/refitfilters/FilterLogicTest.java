package starsector.refitfilters;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.ScrollPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import java.lang.reflect.Proxy;
import java.util.*;

public class FilterLogicTest {
  public static class Picker { final Inner inner = new Inner(); public Inner getInnerPanel(){return inner;} }
  public static class Inner { final Controls controls=new Controls(); final Items items=new Items(); public List<Object> getChildrenCopy(){return Arrays.<Object>asList(controls,items);} }
  // The actual vanilla filter bar uses a four-argument addItem, not the list's one-argument overload.
  public static class Controls { public void addItem(Object id,String label,java.awt.Color color,String tooltip){} }
  public static class Items { final List<Object> items=new ArrayList<Object>(); public List<Object> getItems(){return items;} public void clear(){items.clear();} public void addItem(Object item){items.add(item);} }
  public static class Item { final Tooltip tooltip; Item(WeaponSpecAPI spec){tooltip=new Tooltip(spec);} public Tooltip getTooltip(){return tooltip;} }
  public static class Tooltip { WeaponSpecAPI spec; Tooltip(WeaponSpecAPI s){spec=s;} }
  public static class FighterItem { final FighterTooltip tooltip; FighterItem(FighterWingSpecAPI spec){tooltip=new FighterTooltip(spec);} public FighterTooltip getTooltip(){return tooltip;} }
  public static class FighterTooltip { FighterWingSpecAPI spec; FighterTooltip(FighterWingSpecAPI s){spec=s;} }
  static WeaponSpecAPI weapon(final float range){return weapon(range,false);}
  static WeaponSpecAPI weapon(final float range,final boolean beam){return weapon(range,beam,null);}
  static WeaponSpecAPI weapon(final float range,final boolean beam,final DamageType damageType){
    return (WeaponSpecAPI)Proxy.newProxyInstance(WeaponSpecAPI.class.getClassLoader(),new Class<?>[]{WeaponSpecAPI.class},(p,m,a)->{
      switch(m.getName()){
        case "getMaxRange": return range;
        case "getSize": return WeaponAPI.WeaponSize.MEDIUM;
        case "getPrimaryRoleStr": return "Anti Shield";
        case "getWeaponId": return "test"+range;
        case "getOrdnancePointCost": return range==450f?3f:range==700f?6f:10f;
        case "isBeam": return beam;
        case "getDamageType": return damageType;
        default: if(m.getReturnType()==boolean.class)return false; if(m.getReturnType()==float.class)return 0f; if(m.getReturnType()==int.class)return 0; return null;
      }
    });
  }
  static void require(boolean result,String message){if(!result)throw new AssertionError(message);}
  static FighterWingSpecAPI fighter(final float range){
    return (FighterWingSpecAPI)Proxy.newProxyInstance(FighterWingSpecAPI.class.getClassLoader(),new Class<?>[]{FighterWingSpecAPI.class},(p,m,a)->{
      switch(m.getName()){
        case "getRange": return range;
        case "getRoleDesc": return "Bomber";
        case "getId": return "test_fighter_"+range;
        case "getOpCost": return 10f;
        default: if(m.getReturnType()==boolean.class)return false; if(m.getReturnType()==float.class)return 0f; if(m.getReturnType()==int.class)return 0; return null;
      }
    });
  }
  static void testFighterRange() throws Exception {
    FilterMod.State state=new FilterMod.State();FilterMod.RefitScript script=new FilterMod.RefitScript();Picker picker=new Picker();
    FighterItem near=new FighterItem(fighter(2000)), middle=new FighterItem(fighter(4000)), far=new FighterItem(fighter(6000));
    picker.inner.items.items.addAll(Arrays.<Object>asList(near,middle,far));state.minRange="3000";state.maxRange="5000";
    FilterMod.apply(picker,state,true,script);
    require(picker.inner.items.items.equals(Arrays.<Object>asList(middle)),"fighter range must filter wings within inclusive bounds");
    require(script.rangeMaximum==6000,"fighter slider maximum must use available wing range before our filters");
  }
  static void testDamageTypes() throws Exception {
    FilterMod.State state=new FilterMod.State();FilterMod.RefitScript script=new FilterMod.RefitScript();Picker picker=new Picker();
    Item kinetic=new Item(weapon(500,false,DamageType.KINETIC)), explosive=new Item(weapon(700,false,DamageType.HIGH_EXPLOSIVE)), frag=new Item(weapon(900,false,DamageType.FRAGMENTATION));
    picker.inner.items.items.addAll(Arrays.<Object>asList(kinetic,explosive,frag));state.damageTypes.add("HIGH_EXPLOSIVE");state.damageTypes.add("FRAGMENTATION");
    FilterMod.apply(picker,state,false,script);
    require(picker.inner.items.items.equals(Arrays.<Object>asList(explosive,frag)),"multiple damage types must match either selection");
    require(script.listedDamageTypes.equals(new HashSet<String>(Arrays.asList("KINETIC","HIGH_EXPLOSIVE","FRAGMENTATION"))),"selected damage types must not hide other available damage choices");
    picker.inner.items.items.clear();picker.inner.items.items.addAll(Arrays.<Object>asList(kinetic,explosive,frag));state.maxRange="750";script.dirty=true;FilterMod.apply(picker,state,false,script);
    require(picker.inner.items.items.equals(Arrays.<Object>asList(explosive)),"damage and range filters must combine");
    require(script.listedDamageTypes.equals(new HashSet<String>(Arrays.asList("KINETIC","HIGH_EXPLOSIVE"))),"other filters must limit available damage choices");
    state.clear();require(state.damageTypes.isEmpty(),"clear must reset damage selections");
    require("UNKNOWN".equals(FilterMod.damageTypeKey(weapon(500,false,null))),"unspecified damage must remain selectable");
  }
  static void testElementRemoval(){
    final UIComponentAPI[] removed=new UIComponentAPI[1];
    CustomPanelAPI panel=(CustomPanelAPI)Proxy.newProxyInstance(CustomPanelAPI.class.getClassLoader(),new Class<?>[]{CustomPanelAPI.class},(p,m,a)->{if(m.getName().equals("removeComponent"))removed[0]=(UIComponentAPI)a[0];return null;});
    ScrollPanelAPI wrapper=(ScrollPanelAPI)Proxy.newProxyInstance(ScrollPanelAPI.class.getClassLoader(),new Class<?>[]{ScrollPanelAPI.class},(p,m,a)->null);
    TooltipMakerAPI scrolling=(TooltipMakerAPI)Proxy.newProxyInstance(TooltipMakerAPI.class.getClassLoader(),new Class<?>[]{TooltipMakerAPI.class},(p,m,a)->m.getName().equals("getExternalScroller")?wrapper:null);
    TooltipMakerAPI plain=(TooltipMakerAPI)Proxy.newProxyInstance(TooltipMakerAPI.class.getClassLoader(),new Class<?>[]{TooltipMakerAPI.class},(p,m,a)->null);
    FilterMod.removeUIElement(panel,scrolling);require(removed[0]==wrapper,"scrolling menu must remove its wrapper");
    FilterMod.removeUIElement(panel,plain);require(removed[0]==plain,"non-scrolling element must remove itself");
  }
  static void testTwoHandleSlider(){
    FilterMod.State state=new FilterMod.State(); FilterMod.RefitScript script=new FilterMod.RefitScript();script.rangeMaximum=1000;
    FilterMod.UI ui=new FilterMod.UI(state,false,null,script);FilterMod.UI.Slider slider=ui.new Slider("range",null,null);
    require(slider.minimum()==0&&slider.upper()==1000,"default slider must span current range");
    slider.moveValue(500,true);require(slider.minimum()==500&&slider.upper()==1000,"minimum handle moves independently");
    slider.moveValue(900,false);require(slider.minimum()==500&&slider.upper()==900,"maximum handle moves independently");
    slider.moveValue(1000,true);require(slider.minimum()==900&&slider.upper()==900,"minimum cannot cross maximum");
    slider.moveValue(400,false);require(slider.minimum()==900&&slider.upper()==900,"maximum cannot cross minimum");
    slider.moveValue(1000,false);script.rangeMaximum=1200;require(slider.upper()==1200,"full-range maximum must follow the current picker");
    slider.moveValue(0,true);slider.moveValue(0,false);require(slider.minimum()==0&&slider.upper()==0,"both handles can be at zero");
    boolean chooseMin=FilterMod.chooseMinimumHandle(10f,10f,10,20);require(!chooseMin,"dragging right from overlapping zero handles must move maximum");
    slider.moveValue(100,chooseMin);require(slider.minimum()==0&&slider.upper()==100,"maximum must be recoverable from zero");
    require(FilterMod.chooseMinimumHandle(100f,100f,100,90),"dragging left from overlapping handles must move minimum");
    state.clear();slider.moveValue(124,true);require(slider.minimum()==100,"range handle must snap to 50-unit increments");
    slider.moveValue(126,true);require(slider.minimum()==150,"range handle must round to the nearest 50");
    script.opMaximum=20;FilterMod.UI.Slider op=ui.new Slider("op",null,null);op.moveValue(7,false);require(op.upper()==7,"OP slider must retain 1-unit increments");
    script.crewMaximum=8;FilterMod.UI.Slider crew=ui.new Slider("crew",null,null);crew.moveValue(3,false);require(crew.upper()==3,"crew slider must retain 1-unit increments");
    script.rangeMaximum=925;state.clear();slider.moveValue(925,false);require(slider.upper()==925,"an unaligned maximum must remain reachable");
  }
  public static void main(String[] args) throws Exception {
    testElementRemoval();
    testTwoHandleSlider();
    testFighterRange();
    testDamageTypes();
    require(FilterMod.filterPanelHeight(600)==600&&FilterMod.filterPanelHeight(200)==450,"filter panel should match tall pickers and retain room for controls on short ones");
    FilterMod.State state=new FilterMod.State(); FilterMod.RefitScript script=new FilterMod.RefitScript(); Picker picker=new Picker();
    Item shortWeapon=new Item(weapon(450)), boundaryWeapon=new Item(weapon(700)), longWeapon=new Item(weapon(900));
    picker.inner.items.items.addAll(Arrays.<Object>asList(shortWeapon,boundaryWeapon,longWeapon));
    state.minRange="700"; FilterMod.apply(picker,state,false,script);
    require(picker.inner.items.items.equals(Arrays.<Object>asList(boundaryWeapon,longWeapon)),"700 minimum should keep 700 and above");
    require(script.rangeMaximum==900&&script.opMaximum==10,"sliders must use the maximum of the vanilla picker before our filters");
    require(script.listedSizes.equals(new HashSet<String>(Arrays.asList("MEDIUM"))),"size choices must contain only available sizes");
    require(script.listedTypes.equals(new HashSet<String>(Arrays.asList("projectile"))),"type choices must exclude beam when no matching weapon is a beam");
    FilterMod.apply(picker,state,false,script); require(picker.inner.items.items.size()==2,"unchanged list must remain stable");
    // Simulate the game rebuilding its original list after changing a filter.
    picker.inner.items.items.clear();picker.inner.items.items.addAll(Arrays.<Object>asList(shortWeapon,boundaryWeapon,longWeapon));
    state.minRange="";state.maxRange="700";script.dirty=true;FilterMod.apply(picker,state,false,script);
    require(picker.inner.items.items.equals(Arrays.<Object>asList(shortWeapon,boundaryWeapon)),"700 maximum should include 700");
    picker.inner.items.items.clear();picker.inner.items.items.addAll(Arrays.<Object>asList(shortWeapon,boundaryWeapon,longWeapon));
    state.maxRange="";state.maxOp="6";script.dirty=true;FilterMod.apply(picker,state,false,script);
    require(picker.inner.items.items.equals(Arrays.<Object>asList(shortWeapon,boundaryWeapon)),"6 OP maximum should remove the 10 OP weapon");
    state.clear();state.roles.add("Anti Shield");state.types.add("beam");require(!FilterMod.matches(weapon(700),state,false),"projectile must not match beam");
    state.types.add("projectile");state.sizes.add("MEDIUM");state.sizes.add("SMALL");require(FilterMod.matches(weapon(700),state,false),"multiple choices within a filter should match either selection");
    state.roles.clear();state.roles.add("Anti Armor");state.roles.add("Anti Shield");require(FilterMod.matches(weapon(700),state,false),"multiple roles should match either role");
    require(!FilterMod.matchesAny("Heavy Fighter",new HashSet<String>(Arrays.asList("Fighter"))),"specific fighter roles should not match other role labels");
    state.clear();require(state.minRange.isEmpty()&&state.maxRange.isEmpty()&&state.factions.isEmpty()&&state.roles.isEmpty(),"clear resets state");
    require(FilterMod.inside(800,"800","900")&&FilterMod.inside(900,"800","900")&&!FilterMod.inside(901,"800","900"),"range bounds must be inclusive");
    Picker mixed=new Picker();FilterMod.State mixedState=new FilterMod.State();FilterMod.RefitScript mixedScript=new FilterMod.RefitScript();
    mixed.inner.items.items.add(new Item(weapon(500,false)));mixed.inner.items.items.add(new Item(weapon(500,true)));mixedState.types.add("projectile");FilterMod.apply(mixed,mixedState,false,mixedScript);
    require(mixed.inner.items.items.size()==1&&mixedScript.listedTypes.contains("beam")&&mixedScript.listedTypes.contains("projectile"),"type choices must retain matching alternatives while the type filter is active");
    Picker limited=new Picker();FilterMod.State limitedState=new FilterMod.State();FilterMod.RefitScript limitedScript=new FilterMod.RefitScript();
    limited.inner.items.items.add(new Item(weapon(500,false)));limited.inner.items.items.add(new Item(weapon(900,true)));limitedState.maxRange="600";FilterMod.apply(limited,limitedState,false,limitedScript);
    require(limitedScript.listedTypes.equals(new HashSet<String>(Arrays.asList("projectile"))),"other active filters must limit available type choices");
    require(FilterMod.sliderValue(0f,1000)==0&&FilterMod.sliderValue(.5f,1000)==500&&FilterMod.sliderValue(2f,1000)==1000,"slider positions must map and clamp to current maximum");
    require(FilterMod.snapSliderValue(124,1000,50)==100&&FilterMod.snapSliderValue(126,1000,50)==150,"slider values should snap to the nearest step");
    require(FilterMod.snapSliderValue(925,925,50)==925&&FilterMod.snapSliderValue(0,15,50)==0&&FilterMod.snapSliderValue(15,15,50)==15,"slider endpoints must stay reachable even when maximum is not divisible by step");
    require("Common".equals(FilterMod.manufacturerKey(" Common ")),"manufacturer should be the equipment design type");
    require("Common / unknown".equals(FilterMod.manufacturerKey(null)),"missing manufacturer must remain identifiable");
    require("Auroran Federation".equals(FilterMod.manufacturerKey("Auroran Federation")),"modded manufacturer names must be preserved");
    System.out.println("Filter logic tests passed");
  }
}
