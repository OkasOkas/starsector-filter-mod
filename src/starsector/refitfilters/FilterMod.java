package starsector.refitfilters;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.ui.*;
import java.lang.invoke.*;
import java.util.*;

/** Experimental 0.98a picker integration. UI traversal based on Refit Filters Weapon Class (CC0). */
public final class FilterMod extends BaseModPlugin {
  @Override public void onGameLoad(boolean newGame) { Global.getSector().addTransientScript(new RefitScript()); }
  static final class State {
    String minRange="", maxRange="", minOp="", maxOp="", minCrew="", maxCrew="", size="", role="", type="", faction="";
    void clear(){ minRange=maxRange=minOp=maxOp=minCrew=maxCrew=size=role=type=faction=""; }
  }
  static final class RefitScript implements EveryFrameScript {
    final State weapons = new State(), fighters = new State();
    Object lastPicker; CustomPanelAPI panel; UIPanelAPI parent; boolean inRefit; long nextCheck;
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
        if(picker==null){lastPicker=null; if(panel!=null && parent!=null){parent.removeComponent(panel);} panel=null; parent=null; return;}
        if(picker!=lastPicker){ if(panel!=null && parent!=null) parent.removeComponent(panel); parent=(UIPanelAPI)core; lastPicker=picker; panel=makePanel((UIComponentAPI)picker,fighter?fighters:weapons,fighter,parent); }
        apply(picker, fighter?fighters:weapons, fighter);
      } catch(Throwable e){ Global.getLogger(FilterMod.class).warn("Refit filter integration unavailable",e); lastPicker=null; nextCheck=System.nanoTime()+10000000000L; }
    }
  }
  // Use method handles because Starsector's script classloader blocks direct java.lang.reflect references.
  static final Class<?> METHOD=loadJdk("java.lang.reflect.Method"), FIELD=loadJdk("java.lang.reflect.Field");
  static Class<?> loadJdk(String name){ try{return Class.forName(name,false,Class.class.getClassLoader());}catch(Exception e){throw new RuntimeException(e);} }
  static Object invokeHandle(Object receiver,String name,Class<?> result,Class<?>[] signature,Object... arguments) throws Exception {
    try { MethodHandle h=MethodHandles.lookup().findVirtual(receiver.getClass(),name,MethodType.methodType(result,signature)); return h.bindTo(receiver).invokeWithArguments(arguments); }
    catch(Throwable e){if(e instanceof Exception)throw (Exception)e;throw new RuntimeException(e);}
  }
  static Object callStatic(String c,String n) throws Exception {if(c.equals("com.fs.state.AppDriver")&&n.equals("getInstance"))return com.fs.state.AppDriver.getInstance();throw new IllegalArgumentException(c);}
  static Object method(Object o,String n,int count) throws Exception {
    if(o==null)return null;
    Class<?> methodArray=Class.forName("[Ljava.lang.reflect.Method;",false,Class.class.getClassLoader());
    Object[] methods=(Object[])invokeHandle(o.getClass(),"getMethods",methodArray,new Class<?>[0]);
    for(Object m:methods){String name=(String)invokeHandle(m,"getName",String.class,new Class<?>[0]);Class<?>[] params=(Class<?>[])invokeHandle(m,"getParameterTypes",Class[].class,new Class<?>[0]);if(name.equals(n)&&params.length==count)return m;} return null;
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
  static boolean contains(String value,String filter){return filter.trim().isEmpty()||(value!=null&&value.toLowerCase(Locale.ROOT).contains(filter.trim().toLowerCase(Locale.ROOT)));}
  static boolean faction(String id,String q,boolean fighter){
    if(q.trim().isEmpty())return true;
    for(FactionAPI f:Global.getSector().getAllFactions()) if(contains(f.getDisplayName(),q)&&(fighter?f.knowsFighter(id):f.knowsWeapon(id)))return true;
    return false;
  }
  static boolean matches(Object o,State s,boolean fighter){
    if(fighter){ FighterWingSpecAPI f=(FighterWingSpecAPI)o;
      if(!contains(f.getRoleDesc(),s.role)||!faction(f.getId(),s.faction,true))return false;
      if(!inside(f.getOpCost(null),s.minOp,s.maxOp))return false;
      if(!s.minCrew.trim().isEmpty()||!s.maxCrew.trim().isEmpty()){if(f.getVariant()==null||f.getVariant().getHullSpec()==null)return false; if(!inside(f.getVariant().getHullSpec().getMinCrew(),s.minCrew,s.maxCrew))return false;} return true;
    }
    WeaponSpecAPI w=(WeaponSpecAPI)o;
    return contains(w.getSize().name(),s.size)&&contains(w.getPrimaryRoleStr(),s.role)&&contains(w.isBeam()?"beam":"projectile",s.type)&&faction(w.getWeaponId(),s.faction,false)&&inside(w.getMaxRange(),s.minRange,s.maxRange)&&inside(w.getOrdnancePointCost(null),s.minOp,s.maxOp);
  }
  static void apply(Object picker,State state,boolean fighter) throws Exception {
    Object inner=call(picker,"getInnerPanel"); Object cs=call(inner,"getChildrenCopy"); if(!(cs instanceof List))return; List<?> children=(List<?>)cs;
    int i=0; while(i<children.size()&&method(children.get(i),"addItem",1)==null)i++; if(i+1>=children.size())return;
    Object list=children.get(i+1), raw=call(list,"getItems"); if(!(raw instanceof List))return;
    List<?> items=new ArrayList<Object>((List<?>)raw); if(items.isEmpty())return;
    Class<?> kind=fighter?FighterWingSpecAPI.class:WeaponSpecAPI.class; List<Object> keep=new ArrayList<Object>();
    for(Object item:items){Object value=spec(item,kind); if(value==null)return; if(matches(value,state,fighter))keep.add(item);}
    if(keep.size()==items.size())return; call(list,"clear");for(Object item:keep)call(list,"addItem",item);
  }
  static CustomPanelAPI makePanel(UIComponentAPI picker,State state,boolean fighter,UIPanelAPI parent){
    UI plugin=new UI(state,fighter,picker); CustomPanelAPI p=Global.getSettings().createCustom(190,450,plugin); plugin.panel=p;
    TooltipMakerAPI ui=p.createUIElement(190,450,false); ui.addSectionHeading("FILTERS",com.fs.starfarer.api.ui.Alignment.MID,0);
    plugin.add(ui,"Role",state.role,0); plugin.add(ui,"Faction",state.faction,1);
    if(!fighter){plugin.add(ui,"Size",state.size,2);plugin.add(ui,"Type",state.type,3);plugin.add(ui,"Range min",state.minRange,4);plugin.add(ui,"Range max",state.maxRange,5);}
    plugin.add(ui,"OP min",state.minOp,6);plugin.add(ui,"OP max",state.maxOp,7);
    if(fighter){plugin.add(ui,"Crew min",state.minCrew,8);plugin.add(ui,"Crew max",state.maxCrew,9);}
    plugin.clear=ui.addButton("CLEAR", "clear", 170, 22, 4); p.addUIElement(ui).inTL(0,0); parent.addComponent(p).rightOfTop(picker,5);return p;
  }
  static final class UI implements CustomUIPanelPlugin {
    final State s; final boolean fighter; final UIComponentAPI picker; final Map<Integer,TextFieldAPI> fields=new LinkedHashMap<Integer,TextFieldAPI>(); ButtonAPI clear; CustomPanelAPI panel; String previous="";
    UI(State s,boolean f,UIComponentAPI p){this.s=s;fighter=f;picker=p;}
    void add(TooltipMakerAPI ui,String label,String v,int id){ui.addPara(label,3);TextFieldAPI t=ui.addTextField(170,18,"graphics/fonts/victor10.fnt",1);t.setText(v);fields.put(id,t);}
    public void advance(float amount){
      if(clear!=null&&clear.isChecked()){clear.setChecked(false);s.clear();for(TextFieldAPI t:fields.values())t.setText("");}
      s.role=value(0);s.faction=value(1);if(!fighter){s.size=value(2);s.type=value(3);s.minRange=value(4);s.maxRange=value(5);}s.minOp=value(6);s.maxOp=value(7);if(fighter){s.minCrew=value(8);s.maxCrew=value(9);}
      String now=fields.toString();StringBuilder b=new StringBuilder();for(TextFieldAPI t:fields.values())b.append(t.getText()).append('\u0001');now=b.toString();
      if(!now.equals(previous)){previous=now;try{call(picker,"notifyFilterChanged");}catch(Exception ignored){}}
    }
    String value(int i){TextFieldAPI t=fields.get(i);return t==null?"":t.getText();}
    public void positionChanged(PositionAPI p){} public void renderBelow(float a){} public void render(float a){} public void processInput(List<InputEventAPI> e){} public void buttonPressed(Object id){}
  }
}





