package starsector.refitfilters;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.ui.*;
import java.lang.invoke.*;
import java.util.*;
import org.lwjgl.opengl.GL11;
import org.lwjgl.input.Keyboard;

/** Experimental 0.98a picker integration. UI traversal based on Refit Filters Weapon Class (CC0). */
public final class FilterMod extends BaseModPlugin {
  @Override public void onGameLoad(boolean newGame) { Global.getSector().addTransientScript(new RefitScript()); Global.getSector().addTransientScript(new ShipMarketFilters()); }
  static final class State {
    String minRange="", maxRange="", minOp="", maxOp="", minCrew="", maxCrew="";
    final Set<String> sizes=new LinkedHashSet<String>(), roles=new LinkedHashSet<String>(), types=new LinkedHashSet<String>(), damageTypes=new LinkedHashSet<String>(), factions=new LinkedHashSet<String>();
    final Map<String,Set<String>> factionCache=new HashMap<String,Set<String>>();
    void clear(){ minRange=maxRange=minOp=maxOp=minCrew=maxCrew=""; sizes.clear();roles.clear();types.clear();damageTypes.clear();factions.clear(); }
  }
  static final class RefitScript implements EveryFrameScript {
    final State weapons = new State(), fighters = new State();
    Object lastPicker; CustomPanelAPI panel; UIPanelAPI parent; boolean inRefit; long nextCheck;
    Object lastList, lastFirst, lastLast; int lastCount=-1; boolean dirty=true;
    int rangeMaximum, opMaximum, crewMaximum; final Set<String> listedRoles=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER); final Set<String> listedSizes=new HashSet<String>(),listedTypes=new HashSet<String>(),listedDamageTypes=new HashSet<String>(); final Set<String> listedIds=new HashSet<String>();
    public boolean isDone(){ return false; }
    public boolean runWhilePaused(){ return true; }
    public void advance(float amount){
      try {
        if(Global.getSector().getCampaignUI().getCurrentCoreTab()!=CoreUITabId.REFIT){
          if(inRefit && !Global.getSector().getCampaignUI().isShowingDialog() && Global.getSector().getCampaignUI().getCurrentCoreTab()==null){ weapons.clear(); fighters.clear(); inRefit=false; }
          if(panel!=null && parent!=null) parent.removeComponent(panel); lastPicker=null; panel=null; parent=null; return;
        }
        inRefit=true; long now=System.nanoTime(); if(now<nextCheck) return; nextCheck=now+150000000L;
        Object driver=callStatic("com.fs.state.AppDriver","getInstance"); Object state=call(driver,"getCurrentState");
        Object dialog=call(state,"getEncounterDialog"); Object core=dialog!=null?call(dialog,"getCoreUI"):call(state,"getCore");
        if(!(core instanceof UIPanelAPI)) return;
        Object picker=find(core,"getPickedWeaponSpec",new IdentityHashMap<Object,Boolean>(),0); boolean fighter=false;
        if(picker==null){ picker=find(core,"getPickedFighterSpec",new IdentityHashMap<Object,Boolean>(),0); fighter=true; }
        if(picker==null){lastPicker=null; lastList=null; if(panel!=null && parent!=null){parent.removeComponent(panel);} panel=null; parent=null; return;}
        if(picker!=lastPicker){ if(panel!=null && parent!=null) parent.removeComponent(panel); parent=(UIPanelAPI)core; lastPicker=picker; lastList=null; dirty=true; rangeMaximum=opMaximum=crewMaximum=0;listedRoles.clear();listedSizes.clear();listedTypes.clear();listedDamageTypes.clear();listedIds.clear();panel=makePanel((UIComponentAPI)picker,fighter?fighters:weapons,fighter,parent,this); }
        if(panel!=null){float height=filterPanelHeight(((UIComponentAPI)picker).getPosition().getHeight());if(Math.abs(panel.getPosition().getHeight()-height)>0.5f)panel.getPosition().setSize(190f,height);}
        apply(picker, fighter?fighters:weapons, fighter,this);
      } catch(Throwable e){ Global.getLogger(FilterMod.class).warn("Refit filter integration unavailable",e); lastPicker=null; nextCheck=System.nanoTime()+10000000000L; }
    }
  }
  // Use method handles because Starsector's script classloader blocks direct java.lang.reflect references.
  static final Class<?> METHOD=loadJdk("java.lang.reflect.Method"), FIELD=loadJdk("java.lang.reflect.Field");
  static final Map<String,Object> METHOD_CACHE=new HashMap<String,Object>();
  static final Set<String> NO_METHOD=new HashSet<String>();
  static final Map<String,MethodHandle> HANDLE_CACHE=new HashMap<String,MethodHandle>();
  static Class<?> loadJdk(String name){ try{return Class.forName(name,false,Class.class.getClassLoader());}catch(Exception e){throw new RuntimeException(e);} }
  static Object invokeHandle(Object receiver,String name,Class<?> result,Class<?>[] signature,Object... arguments) throws Exception {
    try { String key=receiver.getClass().getName()+"#"+name+MethodType.methodType(result,signature); MethodHandle h=HANDLE_CACHE.get(key); if(h==null){h=MethodHandles.lookup().findVirtual(receiver.getClass(),name,MethodType.methodType(result,signature)); HANDLE_CACHE.put(key,h);} return h.bindTo(receiver).invokeWithArguments(arguments); }
    catch(Throwable e){if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
  }
  static Object callStatic(String c,String n) throws Exception {if(c.equals("com.fs.state.AppDriver")&&n.equals("getInstance"))return com.fs.state.AppDriver.getInstance();throw new IllegalArgumentException(c);}
  static Object method(Object o,String n,int count) throws Exception {
    if(o==null)return null;
    String key=o.getClass().getName()+"#"+n+"#"+count; if(METHOD_CACHE.containsKey(key))return METHOD_CACHE.get(key); if(NO_METHOD.contains(key))return null;
    Class<?> methodArray=Class.forName("[Ljava.lang.reflect.Method;",false,Class.class.getClassLoader());
    Object[] methods=(Object[])invokeHandle(o.getClass(),"getMethods",methodArray,new Class<?>[0]);
    for(Object m:methods){String name=(String)invokeHandle(m,"getName",String.class,new Class<?>[0]);Class<?>[] params=(Class<?>[])invokeHandle(m,"getParameterTypes",Class[].class,new Class<?>[0]);if(name.equals(n)&&params.length==count){METHOD_CACHE.put(key,m);return m;}} NO_METHOD.add(key); return null;
  }
  static Object call(Object o,String n,Object... args) throws Exception {
    Object m=method(o,n,args.length);if(m==null)return null;
    invokeHandle(m,"setAccessible",void.class,new Class<?>[]{boolean.class},true);
    return invokeHandle(m,"invoke",Object.class,new Class<?>[]{Object.class,Object[].class},o,args);
  }
  static Object find(Object o,String name,IdentityHashMap<Object,Boolean> seen,int depth) throws Exception {
    if(o==null||depth>16||seen.put(o,Boolean.TRUE)!=null)return null;
    if(method(o,name,0)!=null)return o;
    Object children=call(o,"getChildrenCopy"); if(children instanceof Iterable)for(Object c:(Iterable<?>)children){Object v=find(c,name,seen,depth+1);if(v!=null)return v;} return null;
  }
  static Object spec(Object item,Class<?> type) throws Exception {
    Object tip=call(item,"getTooltip"); if(tip==null)return null;
    Class<?> fieldArray=Class.forName("[Ljava.lang.reflect.Field;",false,Class.class.getClassLoader());
    for(Class<?> c=tip.getClass();c!=null;c=c.getSuperclass()){
      Object[] fields=(Object[])invokeHandle(c,"getDeclaredFields",fieldArray,new Class<?>[0]);
      for(Object f:fields){Class<?> ft=(Class<?>)invokeHandle(f,"getType",Class.class,new Class<?>[0]); if(type.isAssignableFrom(ft)){
        invokeHandle(f,"setAccessible",void.class,new Class<?>[]{boolean.class},true);
        Object value=invokeHandle(f,"get",Object.class,new Class<?>[]{Object.class},tip);if(type.isInstance(value))return value;
      }}
    }return null;
  }
  static boolean inside(float n,String min,String max){try {return (min.trim().isEmpty()||n>=Float.parseFloat(min.trim()))&&(max.trim().isEmpty()||n<=Float.parseFloat(max.trim()));}catch(NumberFormatException e){return true;}}
  static float filterPanelHeight(float pickerHeight){return Math.max(450f,pickerHeight);}
  static int sliderValue(float fraction,int maximum){return Math.round(Math.max(0f,Math.min(1f,fraction))*Math.max(0,maximum));}
  static int snapSliderValue(int value,int maximum,int step){
    int end=Math.max(0,maximum), bounded=Math.max(0,Math.min(end,value));
    if(bounded==end||end==0)return end;
    int snapped=(int)(Math.round((double)bounded/Math.max(1,step))*Math.max(1,step));
    return Math.min(end,snapped);
  }
  static boolean chooseMinimumHandle(float low,float high,int startX,int currentX){if(Math.abs(low-high)<1f&&currentX!=startX)return currentX<startX;return Math.abs(startX-low)<Math.abs(startX-high);}
  static boolean matchesAny(String value,Set<String> filters){if(filters.isEmpty())return true;for(String filter:filters)if(value!=null&&value.equalsIgnoreCase(filter))return true;return false;}
  static String damageTypeKey(WeaponSpecAPI weapon){return weapon.getDamageType()==null?"UNKNOWN":weapon.getDamageType().name();}
  static String damageTypeLabel(String key){if("HIGH_EXPLOSIVE".equals(key))return "High Explosive";if("FRAGMENTATION".equals(key))return "Fragmentation";if("KINETIC".equals(key))return "Kinetic";if("ENERGY".equals(key))return "Energy";if("OTHER".equals(key))return "Other";return "Unknown";}
  static final String COMMON_FACTION="Common / unknown";
  static String manufacturerKey(String design){return design==null||design.trim().isEmpty()?COMMON_FACTION:design.trim();}
  static Set<String> itemFactions(String id,State state,boolean fighter){
    String key=(fighter?"f:":"w:")+id;Set<String> cached=state.factionCache.get(key);if(cached!=null)return cached;
    Set<String> result=new HashSet<String>();try{
      String design;
      if(fighter){FighterWingSpecAPI spec=Global.getSettings().getFighterWingSpec(id);design=spec.getVariant()==null||spec.getVariant().getHullSpec()==null?null:spec.getVariant().getHullSpec().getManufacturer();}
      else {WeaponSpecAPI spec=Global.getSettings().getWeaponSpec(id);design=spec.getManufacturer();}
      result.add(manufacturerKey(design));
    }catch(RuntimeException e){Global.getLogger(FilterMod.class).warn("Unable to identify equipment manufacturer: "+id,e);}
    if(result.isEmpty())result.add(COMMON_FACTION);state.factionCache.put(key,result);return result;
  }
  static boolean faction(String id,State state,boolean fighter){
    Set<String> selected=state.factions;
    if(selected.isEmpty())return true;
    for(String candidate:itemFactions(id,state,fighter))if(selected.contains(candidate))return true;
    return false;
  }
  static Map<String,String> availableFactions(Object picker,boolean fighter,RefitScript script,State state) throws Exception {
    Set<String> factionIds=new HashSet<String>();for(String id:script.listedIds)factionIds.addAll(itemFactions(id,state,fighter));
    Map<String,String> options=new TreeMap<String,String>(String.CASE_INSENSITIVE_ORDER);
    for(String manufacturer:factionIds)options.put(manufacturer,manufacturer);
    return options;
  }
  static boolean matches(Object o,State s,boolean fighter){return matches(o,s,fighter,"");}
  static boolean matches(Object o,State s,boolean fighter,String ignore){
    if(fighter){ FighterWingSpecAPI f=(FighterWingSpecAPI)o;
      if((!"role".equals(ignore)&&!matchesAny(f.getRoleDesc(),s.roles))||(!"faction".equals(ignore)&&!faction(f.getId(),s,true)))return false;
      if(!inside(f.getRange(),s.minRange,s.maxRange))return false;
      if((!s.minOp.trim().isEmpty()||!s.maxOp.trim().isEmpty())&&!inside(f.getOpCost(null),s.minOp,s.maxOp))return false;
      if(!s.minCrew.trim().isEmpty()||!s.maxCrew.trim().isEmpty()){if(f.getVariant()==null||f.getVariant().getHullSpec()==null)return false; if(!inside(f.getVariant().getHullSpec().getMinCrew(),s.minCrew,s.maxCrew))return false;} return true;
    }
    WeaponSpecAPI w=(WeaponSpecAPI)o;
    return ("size".equals(ignore)||matchesAny(w.getSize().name(),s.sizes))&&("role".equals(ignore)||matchesAny(w.getPrimaryRoleStr(),s.roles))&&("type".equals(ignore)||matchesAny(w.isBeam()?"beam":"projectile",s.types))&&("damage".equals(ignore)||matchesAny(damageTypeKey(w),s.damageTypes))&&("faction".equals(ignore)||faction(w.getWeaponId(),s,false))&&inside(w.getMaxRange(),s.minRange,s.maxRange)&&((s.minOp.trim().isEmpty()&&s.maxOp.trim().isEmpty())||inside(w.getOrdnancePointCost(null),s.minOp,s.maxOp));
  }
  static void apply(Object picker,State state,boolean fighter,RefitScript script) throws Exception {
    Object inner=call(picker,"getInnerPanel"); Object cs=call(inner,"getChildrenCopy"); if(!(cs instanceof List))return; List<?> children=(List<?>)cs;
    int i=0; while(i<children.size()&&method(children.get(i),"addItem",4)==null)i++; if(i+1>=children.size())return;
    Object list=children.get(i+1), raw=call(list,"getItems"); if(!(raw instanceof List))return;
    List<?> items=new ArrayList<Object>((List<?>)raw); Object first=items.isEmpty()?null:items.get(0), last=items.isEmpty()?null:items.get(items.size()-1);
    if(!script.dirty && list==script.lastList && items.size()==script.lastCount && first==script.lastFirst && last==script.lastLast)return;
    script.dirty=false; script.lastList=list; script.lastCount=items.size(); script.lastFirst=first; script.lastLast=last;
    if(items.isEmpty())return;
    Class<?> kind=fighter?FighterWingSpecAPI.class:WeaponSpecAPI.class; List<Object> keep=new ArrayList<Object>();
    int maxRange=0,maxOp=0,maxCrew=0;Set<String> roles=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER),sizes=new HashSet<String>(),types=new HashSet<String>(),damageTypes=new HashSet<String>(),ids=new HashSet<String>();
    for(Object item:items){Object value=spec(item,kind); if(value==null)return;
      if(fighter){FighterWingSpecAPI f=(FighterWingSpecAPI)value;if(matches(value,state,true,"faction"))ids.add(f.getId());if(matches(value,state,true,"role")&&f.getRoleDesc()!=null&&!f.getRoleDesc().trim().isEmpty())roles.add(f.getRoleDesc().trim());maxRange=Math.max(maxRange,(int)Math.ceil(f.getRange()));try{maxOp=Math.max(maxOp,(int)Math.ceil(f.getOpCost(null)));}catch(RuntimeException ignored){} if(f.getVariant()!=null&&f.getVariant().getHullSpec()!=null)maxCrew=Math.max(maxCrew,(int)Math.ceil(f.getVariant().getHullSpec().getMinCrew()));}
      else {WeaponSpecAPI w=(WeaponSpecAPI)value;if(matches(value,state,false,"faction"))ids.add(w.getWeaponId());if(matches(value,state,false,"size")&&w.getSize()!=null)sizes.add(w.getSize().name());if(matches(value,state,false,"type"))types.add(w.isBeam()?"beam":"projectile");if(matches(value,state,false,"damage"))damageTypes.add(damageTypeKey(w));if(matches(value,state,false,"role")&&w.getPrimaryRoleStr()!=null&&!w.getPrimaryRoleStr().trim().isEmpty())roles.add(w.getPrimaryRoleStr().trim());maxRange=Math.max(maxRange,(int)Math.ceil(w.getMaxRange()));try{maxOp=Math.max(maxOp,(int)Math.ceil(w.getOrdnancePointCost(null)));}catch(RuntimeException ignored){}}
      if(matches(value,state,fighter))keep.add(item);
    }
    script.rangeMaximum=maxRange;script.opMaximum=maxOp;script.crewMaximum=maxCrew;script.listedRoles.clear();script.listedRoles.addAll(roles);script.listedSizes.clear();script.listedSizes.addAll(sizes);script.listedTypes.clear();script.listedTypes.addAll(types);script.listedDamageTypes.clear();script.listedDamageTypes.addAll(damageTypes);script.listedIds.clear();script.listedIds.addAll(ids);
    if(keep.size()==items.size())return; call(list,"clear");for(Object item:keep)call(list,"addItem",item);
    script.lastCount=keep.size(); script.lastFirst=keep.isEmpty()?null:keep.get(0); script.lastLast=keep.isEmpty()?null:keep.get(keep.size()-1);
  }
  // Scrollable UI elements are wrapped by the game; remove the wrapper from the parent.
  static void removeUIElement(CustomPanelAPI panel,TooltipMakerAPI element){
    ScrollPanelAPI scroller=element.getExternalScroller();
    panel.removeComponent(scroller==null?element:scroller);
  }
  static CustomPanelAPI makePanel(UIComponentAPI picker,State state,boolean fighter,UIPanelAPI parent,RefitScript script){
    float height=filterPanelHeight(picker.getPosition().getHeight());UI plugin=new UI(state,fighter,picker,script); CustomPanelAPI p=Global.getSettings().createCustom(190,height,plugin); plugin.panel=p;
    TooltipMakerAPI ui=p.createUIElement(190,height,false); ui.addSectionHeading("FILTERS",Global.getSettings().getBasePlayerColor(),new java.awt.Color(8,20,24),Alignment.MID,0);
    ui.addPara("Role",3); plugin.roleButton=plugin.button(ui,"Role: All", "role", 170);
    ui.addPara("Manufacturer",3); plugin.factionButton=plugin.button(ui,"Maker: All", "faction", 170);
    if(!fighter){ui.addPara("Size",3);plugin.sizeButton=plugin.button(ui,"Size: All", "size", 170);ui.addPara("Type",3);plugin.typeButton=plugin.button(ui,"Type: All", "type", 170);ui.addPara("Damage type",3);plugin.damageButton=plugin.button(ui,"Damage: All", "damage", 170);}
    plugin.addSlider(ui,"Range","range");
    plugin.addSlider(ui,"OP cost","op");
    if(fighter)plugin.addSlider(ui,"Crew per fighter","crew");
    plugin.clear=plugin.button(ui,"CLEAR", "clear", 170); plugin.mainUI=ui; p.addUIElement(ui).inTL(0,0); parent.addComponent(p).rightOfTop(picker,0);return p;
  }
  static final class UI implements CustomUIPanelPlugin {
    final State s; final boolean fighter; final UIComponentAPI picker; final RefitScript script; final List<Slider> sliders=new ArrayList<Slider>(); ButtonAPI clear, factionButton, roleButton, typeButton, sizeButton, damageButton, menuBack, menuAll; CustomPanelAPI panel; TooltipMakerAPI mainUI, choiceMenu; boolean mainUIVisible=true; String choiceKind; final Map<ButtonAPI,String> choices=new LinkedHashMap<ButtonAPI,String>(); PositionAPI position; String previous=""; Slider dragging,activeSlider; boolean draggingMinimum,dragAmbiguous; int dragStartX;
    UI(State s,boolean f,UIComponentAPI p,RefitScript script){this.s=s;fighter=f;picker=p;this.script=script;}
    ButtonAPI button(TooltipMakerAPI ui,String label,String id,float width){java.awt.Color base=Global.getSettings().getBasePlayerColor();return ui.addButton(label,id,base,base.darker().darker().darker(),Alignment.MID,CutStyle.NONE,width,20,2);}
    void addSlider(TooltipMakerAPI ui,String label,String key){ui.addPara(label,3);UIComponentAPI track=ui.addSpacer(17);LabelAPI values=ui.addPara("0                        0",1);sliders.add(new Slider(key,track,values));}
    Set<String> selected(String kind){if("faction".equals(kind))return s.factions;if("role".equals(kind))return s.roles;if("type".equals(kind))return s.types;if("damage".equals(kind))return s.damageTypes;return s.sizes;}
    String caption(String label,Set<String> values){return label+": "+(values.isEmpty()?"All":values.size()==1?values.iterator().next():values.size()+" selected");}
    public void advance(float amount){
      if(clear!=null&&clear.isChecked()){clear.setChecked(false);s.clear();closeChoiceMenu();}
      if(factionButton!=null&&factionButton.isChecked()){factionButton.setChecked(false);openChoiceMenu("faction");}
      if(roleButton!=null&&roleButton.isChecked()){roleButton.setChecked(false);openChoiceMenu("role");}
      if(typeButton!=null&&typeButton.isChecked()){typeButton.setChecked(false);openChoiceMenu("type");}
      if(damageButton!=null&&damageButton.isChecked()){damageButton.setChecked(false);openChoiceMenu("damage");}
      if(sizeButton!=null&&sizeButton.isChecked()){sizeButton.setChecked(false);openChoiceMenu("size");}
      if(choiceMenu!=null){if(menuBack!=null&&menuBack.isChecked()){menuBack.setChecked(false);closeChoiceMenu();}else if(menuAll!=null&&menuAll.isChecked()){menuAll.setChecked(false);selected(choiceKind).clear();for(ButtonAPI button:choices.keySet())button.setChecked(false);}else{Set<String> active=selected(choiceKind);for(Map.Entry<ButtonAPI,String> e:choices.entrySet()){if(e.getKey().isChecked())active.add(e.getValue());else active.remove(e.getValue());}}}
      if(factionButton!=null)factionButton.setText(caption("Maker",s.factions));
      if(roleButton!=null)roleButton.setText(caption("Role",s.roles));if(sizeButton!=null)sizeButton.setText(caption("Size",s.sizes));if(typeButton!=null)typeButton.setText(caption("Type",s.types));
      if(damageButton!=null)damageButton.setText(s.damageTypes.size()==1?damageTypeLabel(s.damageTypes.iterator().next()):caption("Damage",s.damageTypes));
      for(Slider slider:sliders)slider.updateLabel();
      String now=s.factions+"|"+s.roles+"|"+s.types+"|"+s.damageTypes+"|"+s.sizes+"|"+s.minRange+"|"+s.maxRange+"|"+s.minOp+"|"+s.maxOp+"|"+s.minCrew+"|"+s.maxCrew;
      if(!now.equals(previous)){previous=now;script.dirty=true;try{call(picker,"notifyFilterChanged");}catch(Exception e){Global.getLogger(FilterMod.class).warn("Unable to refresh refit filters",e);}}
    }
    void closeChoiceMenu(){if(choiceMenu!=null){removeUIElement(panel,choiceMenu);choiceMenu=null;}if(!mainUIVisible){panel.addUIElement(mainUI).inTL(0,0);mainUIVisible=true;}choices.clear();choiceKind=null;menuBack=null;menuAll=null;}
    void openChoiceMenu(String kind){try{
      if(choiceMenu!=null)closeChoiceMenu(); choiceKind=kind;
      Map<String,String> options=new LinkedHashMap<String,String>();
      if("faction".equals(kind))options.putAll(availableFactions(picker,fighter,script,s));
      else if("size".equals(kind)){if(script.listedSizes.contains("SMALL"))options.put("Small","SMALL");if(script.listedSizes.contains("MEDIUM"))options.put("Medium","MEDIUM");if(script.listedSizes.contains("LARGE"))options.put("Large","LARGE");}
      else if("type".equals(kind)){if(script.listedTypes.contains("projectile"))options.put("Projectile","projectile");if(script.listedTypes.contains("beam"))options.put("Beam","beam");}
      else if("damage".equals(kind)){if(script.listedDamageTypes.contains("KINETIC"))options.put("Kinetic","KINETIC");if(script.listedDamageTypes.contains("HIGH_EXPLOSIVE"))options.put("High Explosive","HIGH_EXPLOSIVE");if(script.listedDamageTypes.contains("FRAGMENTATION"))options.put("Fragmentation","FRAGMENTATION");if(script.listedDamageTypes.contains("ENERGY"))options.put("Energy","ENERGY");if(script.listedDamageTypes.contains("OTHER"))options.put("Other","OTHER");if(script.listedDamageTypes.contains("UNKNOWN"))options.put("Unknown","UNKNOWN");}
      else if("role".equals(kind)){for(String role:script.listedRoles)options.put(role,role);}
      removeUIElement(panel,mainUI);mainUIVisible=false;choiceMenu=panel.createUIElement(185,Math.max(440,panel.getPosition().getHeight()-10),true);choiceMenu.addSectionHeading("SELECT "+("faction".equals(kind)?"MANUFACTURER":kind.toUpperCase(Locale.ROOT)),Global.getSettings().getBasePlayerColor(),new java.awt.Color(8,20,24),Alignment.MID,0);
      menuBack=button(choiceMenu,"Done", "back", 168);menuAll=button(choiceMenu,"Select all", "all", 168);
      for(Map.Entry<String,String> e:options.entrySet()){ButtonAPI button=choiceMenu.addAreaCheckbox(e.getKey(),e.getValue(),Global.getSettings().getBasePlayerColor(),Global.getSettings().getBasePlayerColor().darker().darker(),Global.getSettings().getBasePlayerColor(),168,20,2);button.setChecked(selected(kind).contains(e.getValue()));choices.put(button,e.getValue());}
      if(options.isEmpty())choiceMenu.addPara("No options available",4);panel.addUIElement(choiceMenu).inTL(2,2);
    }catch(Exception e){Global.getLogger(FilterMod.class).warn("Unable to list filter options",e);closeChoiceMenu();}}
    final class Slider {
      final String key; final UIComponentAPI track; final LabelAPI values;
      Slider(String key,UIComponentAPI track,LabelAPI values){this.key=key;this.track=track;this.values=values;}
      int maximum(){return "range".equals(key)?script.rangeMaximum:"op".equals(key)?script.opMaximum:script.crewMaximum;}
      int step(){return "range".equals(key)?50:1;}
      String minText(){return "range".equals(key)?s.minRange:"op".equals(key)?s.minOp:s.minCrew;}
      String maxText(){return "range".equals(key)?s.maxRange:"op".equals(key)?s.maxOp:s.maxCrew;}
      int parse(String text,int fallback){try{return text.isEmpty()?fallback:Math.max(0,Integer.parseInt(text));}catch(NumberFormatException e){return fallback;}}
      int minimum(){return parse(minText(),0);} int upper(){return parse(maxText(),maximum());}
      void setMinimum(int value){String v=value<=0?"":Integer.toString(value);if("range".equals(key))s.minRange=v;else if("op".equals(key))s.minOp=v;else s.minCrew=v;}
      void setUpper(int value){String v=value>=maximum()?"":Integer.toString(value);if("range".equals(key))s.maxRange=v;else if("op".equals(key))s.maxOp=v;else s.maxCrew=v;}
      float left(){return position.getX()+13f;} float width(){return 160f;} float centerY(){return track.getPosition().getY()+track.getPosition().getHeight()/2f;}
      float xFor(int n){int max=maximum();return left()+(max<=0?0f:Math.min(1f,(float)n/max))*width();}
      void updateLabel(){values.setAlignment(Alignment.MID);values.setText(minimum()+"  -  "+upper());}
      void moveValue(int value,boolean minHandle){int max=maximum();value=snapSliderValue(value,max,step());if(minHandle)setMinimum(Math.min(value,Math.min(upper(),max)));else setUpper(Math.max(value,Math.min(minimum(),max)));}
      void move(int x,boolean minHandle){moveValue(sliderValue((x-left())/width(),maximum()),minHandle);}
      void draw(float alpha){float x1=left(),x2=x1+width(),y=centerY(),low=xFor(minimum()),high=xFor(upper());GL11.glColor4f(.16f,.34f,.40f,.9f*alpha);GL11.glRectf(x1,y-2,x2,y+2);GL11.glColor4f(.12f,.69f,.85f,alpha);GL11.glRectf(low,y-3,high,y+3);GL11.glColor4f(.75f,.92f,.98f,alpha);GL11.glRectf(low-4,y-7,low+4,y+7);GL11.glRectf(high-4,y-7,high+4,y+7);}
    }
    public void positionChanged(PositionAPI p){position=p;}
    public void renderBelow(float a){if(position==null)return; GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS); GL11.glDisable(GL11.GL_TEXTURE_2D); GL11.glEnable(GL11.GL_BLEND); GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);float x=position.getX(),y=position.getY(),w=position.getWidth(),h=position.getHeight();GL11.glColor4f(0.01f,0.03f,0.04f,0.97f*a);GL11.glRectf(x,y,x+w,y+h);java.awt.Color border=Global.getSettings().getBasePlayerColor();GL11.glColor4f(border.getRed()/255f,border.getGreen()/255f,border.getBlue()/255f,0.75f*a);GL11.glRectf(x,y,x+1,y+h);GL11.glRectf(x+w-1,y,x+w,y+h);GL11.glRectf(x,y+h-1,x+w,y+h);GL11.glRectf(x,y,x+w,y+1);GL11.glPopAttrib();}
    public void render(float a){if(!mainUIVisible||position==null)return;GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);for(Slider slider:sliders)slider.draw(a);GL11.glPopAttrib();}
    public void processInput(List<InputEventAPI> events){if(!mainUIVisible||position==null)return;for(InputEventAPI e:events){if(e.isConsumed())continue;if(e.isLMBDownEvent()){for(Slider slider:sliders){if(e.getX()>=slider.left()-7&&e.getX()<=slider.left()+slider.width()+7&&Math.abs(e.getY()-slider.centerY())<=11){dragging=slider;activeSlider=slider;dragStartX=e.getX();float low=slider.xFor(slider.minimum()),high=slider.xFor(slider.upper());dragAmbiguous=Math.abs(low-high)<1f;draggingMinimum=chooseMinimumHandle(low,high,dragStartX,dragStartX);if(!dragAmbiguous)slider.move(e.getX(),draggingMinimum);e.consume();break;}}}else if(dragging!=null&&(e.isMouseMoveEvent()||e.isLMBUpEvent())){if(dragAmbiguous&&e.getX()!=dragStartX){draggingMinimum=chooseMinimumHandle(dragging.xFor(dragging.minimum()),dragging.xFor(dragging.upper()),dragStartX,e.getX());dragAmbiguous=false;}if(!dragAmbiguous)dragging.move(e.getX(),draggingMinimum);if(e.isLMBUpEvent())dragging=null;e.consume();}else if(activeSlider!=null&&e.isKeyDownEvent()&&(e.getEventValue()==Keyboard.KEY_LEFT||e.getEventValue()==Keyboard.KEY_RIGHT)){if(dragAmbiguous){draggingMinimum=e.getEventValue()==Keyboard.KEY_LEFT;dragAmbiguous=false;}int step=activeSlider.step()*(e.isShiftDown()?10:1);int current=draggingMinimum?activeSlider.minimum():activeSlider.upper();activeSlider.moveValue(current+(e.getEventValue()==Keyboard.KEY_LEFT?-step:step),draggingMinimum);e.consume();}}}
    public void buttonPressed(Object id){}
  }
}





