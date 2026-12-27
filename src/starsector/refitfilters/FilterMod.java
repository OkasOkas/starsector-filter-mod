package starsector.refitfilters;

import com.fs.starfarer.api.BaseModPlugin;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.ui.*;
import java.lang.invoke.*;
import java.util.*;
import org.lwjgl.opengl.GL11;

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
    Object lastList, lastFirst, lastLast; int lastCount=-1; boolean dirty=true;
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
        if(picker!=lastPicker){ if(panel!=null && parent!=null) parent.removeComponent(panel); parent=(UIPanelAPI)core; lastPicker=picker; lastList=null; dirty=true; panel=makePanel((UIComponentAPI)picker,fighter?fighters:weapons,fighter,parent,this); }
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
  static boolean contains(String value,String filter){return filter.trim().isEmpty()||(value!=null&&value.toLowerCase(Locale.ROOT).contains(filter.trim().toLowerCase(Locale.ROOT)));}
  static boolean faction(String id,String q,boolean fighter){
    if(q.trim().isEmpty())return true;
    for(FactionAPI f:Global.getSector().getAllFactions()) if(f.getId().equals(q)&&(fighter?f.knowsFighter(id):f.knowsWeapon(id)))return true;
    return false;
  }
  static void addCargoIds(CargoAPI cargo,boolean fighter,Set<String> ids){
    if(cargo==null)return; for(CargoAPI.CargoItemQuantity<String> q:(fighter?cargo.getFighters():cargo.getWeapons())) if(q.getCount()>0)ids.add(q.getItem());
  }
  static Map<String,String> availableFactions(Object picker,boolean fighter) throws Exception {
    Set<String> ids=new HashSet<String>();
    if(Global.getSector().getPlayerFleet()!=null)addCargoIds(Global.getSector().getPlayerFleet().getCargo(),fighter,ids);
    if(Global.getSector().getCampaignUI().getCurrentInteractionDialog()!=null && Global.getSector().getCampaignUI().getCurrentInteractionDialog().getInteractionTarget()!=null){
      MarketAPI market=Global.getSector().getCampaignUI().getCurrentInteractionDialog().getInteractionTarget().getMarket();
      if(market!=null){SubmarketAPI storage=market.getSubmarket(Submarkets.SUBMARKET_STORAGE);if(storage!=null)addCargoIds(storage.getCargoNullOk(),fighter,ids);}
    }
    Object inner=call(picker,"getInnerPanel"), cs=call(inner,"getChildrenCopy");
    if(cs instanceof List){List<?> children=(List<?>)cs;int i=0;while(i<children.size()&&method(children.get(i),"addItem",4)==null)i++;if(i+1<children.size()){
      Object raw=call(children.get(i+1),"getItems");if(raw instanceof List)for(Object item:(List<?>)raw){Object itemSpec=spec(item,fighter?FighterWingSpecAPI.class:WeaponSpecAPI.class);if(itemSpec instanceof FighterWingSpecAPI)ids.add(((FighterWingSpecAPI)itemSpec).getId());else if(itemSpec instanceof WeaponSpecAPI)ids.add(((WeaponSpecAPI)itemSpec).getWeaponId());}
    }}
    Map<String,String> options=new TreeMap<String,String>(String.CASE_INSENSITIVE_ORDER);
    for(FactionAPI faction:Global.getSector().getAllFactions())for(String id:ids)if(fighter?faction.knowsFighter(id):faction.knowsWeapon(id)){String name=faction.getDisplayName();if(options.containsKey(name))name=name+" ["+faction.getId()+"]";options.put(name,faction.getId());break;}
    return options;
  }
  static Set<String> availableRoles(Object picker,boolean fighter) throws Exception {
    Set<String> roles=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
    Object inner=call(picker,"getInnerPanel"), cs=call(inner,"getChildrenCopy");
    if(cs instanceof List){List<?> children=(List<?>)cs;int i=0;while(i<children.size()&&method(children.get(i),"addItem",4)==null)i++;if(i+1<children.size()){
      Object raw=call(children.get(i+1),"getItems");if(raw instanceof List)for(Object item:(List<?>)raw){Object itemSpec=spec(item,fighter?FighterWingSpecAPI.class:WeaponSpecAPI.class);String role=itemSpec instanceof FighterWingSpecAPI?((FighterWingSpecAPI)itemSpec).getRoleDesc():itemSpec instanceof WeaponSpecAPI?((WeaponSpecAPI)itemSpec).getPrimaryRoleStr():null;if(role!=null&&!role.trim().isEmpty())roles.add(role.trim());}
    }}
    return roles;
  }
  static boolean matches(Object o,State s,boolean fighter){
    if(fighter){ FighterWingSpecAPI f=(FighterWingSpecAPI)o;
      if(!contains(f.getRoleDesc(),s.role)||!faction(f.getId(),s.faction,true))return false;
      if((!s.minOp.trim().isEmpty()||!s.maxOp.trim().isEmpty())&&!inside(f.getOpCost(null),s.minOp,s.maxOp))return false;
      if(!s.minCrew.trim().isEmpty()||!s.maxCrew.trim().isEmpty()){if(f.getVariant()==null||f.getVariant().getHullSpec()==null)return false; if(!inside(f.getVariant().getHullSpec().getMinCrew(),s.minCrew,s.maxCrew))return false;} return true;
    }
    WeaponSpecAPI w=(WeaponSpecAPI)o;
    return contains(w.getSize().name(),s.size)&&contains(w.getPrimaryRoleStr(),s.role)&&contains(w.isBeam()?"beam":"projectile",s.type)&&faction(w.getWeaponId(),s.faction,false)&&inside(w.getMaxRange(),s.minRange,s.maxRange)&&((s.minOp.trim().isEmpty()&&s.maxOp.trim().isEmpty())||inside(w.getOrdnancePointCost(null),s.minOp,s.maxOp));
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
    for(Object item:items){Object value=spec(item,kind); if(value==null)return; if(matches(value,state,fighter))keep.add(item);}
    if(keep.size()==items.size())return; call(list,"clear");for(Object item:keep)call(list,"addItem",item);
    script.lastCount=keep.size(); script.lastFirst=keep.isEmpty()?null:keep.get(0); script.lastLast=keep.isEmpty()?null:keep.get(keep.size()-1);
  }
  // Scrollable UI elements are wrapped by the game; remove the wrapper from the parent.
  static void removeUIElement(CustomPanelAPI panel,TooltipMakerAPI element){
    ScrollPanelAPI scroller=element.getExternalScroller();
    panel.removeComponent(scroller==null?element:scroller);
  }
  static CustomPanelAPI makePanel(UIComponentAPI picker,State state,boolean fighter,UIPanelAPI parent,RefitScript script){
    UI plugin=new UI(state,fighter,picker,script); CustomPanelAPI p=Global.getSettings().createCustom(190,450,plugin); plugin.panel=p;
    TooltipMakerAPI ui=p.createUIElement(190,450,false); ui.addSectionHeading("FILTERS",com.fs.starfarer.api.ui.Alignment.MID,0);
    ui.addPara("Role",3); plugin.roleButton=ui.addButton("Role: All", "role", 170, 20, 1);
    ui.addPara("Faction",3); plugin.factionButton=ui.addButton("Faction: All", "faction", 170, 20, 1);
    if(!fighter){ui.addPara("Size",3);plugin.sizeButton=ui.addButton("Size: All", "size", 170, 20, 1);ui.addPara("Type",3);plugin.typeButton=ui.addButton("Type: All", "type", 170, 20, 1);plugin.add(ui,"Range min",state.minRange,4);plugin.add(ui,"Range max",state.maxRange,5);}
    plugin.add(ui,"OP min",state.minOp,6);plugin.add(ui,"OP max",state.maxOp,7);
    if(fighter){plugin.add(ui,"Crew min",state.minCrew,8);plugin.add(ui,"Crew max",state.maxCrew,9);}
    plugin.clear=ui.addButton("CLEAR", "clear", 170, 22, 4); plugin.mainUI=ui; p.addUIElement(ui).inTL(0,0); parent.addComponent(p).rightOfTop(picker,5);return p;
  }
  static final class UI implements CustomUIPanelPlugin {
    final State s; final boolean fighter; final UIComponentAPI picker; final RefitScript script; final Map<Integer,TextFieldAPI> fields=new LinkedHashMap<Integer,TextFieldAPI>(); ButtonAPI clear, factionButton, roleButton, typeButton, sizeButton; CustomPanelAPI panel; TooltipMakerAPI mainUI, choiceMenu; boolean mainUIVisible=true; String choiceKind; final Map<ButtonAPI,String> choices=new LinkedHashMap<ButtonAPI,String>(); PositionAPI position; String previous="";
    UI(State s,boolean f,UIComponentAPI p,RefitScript script){this.s=s;fighter=f;picker=p;this.script=script;}
    void add(TooltipMakerAPI ui,String label,String v,int id){ui.addPara(label,3);TextFieldAPI t=ui.addTextField(170,18,"graphics/fonts/victor10.fnt",1);t.setText(v);fields.put(id,t);}
    public void advance(float amount){
      if(clear!=null&&clear.isChecked()){clear.setChecked(false);s.clear();for(TextFieldAPI t:fields.values())t.setText("");closeChoiceMenu();}
      if(factionButton!=null&&factionButton.isChecked()){factionButton.setChecked(false);openChoiceMenu("faction");}
      if(roleButton!=null&&roleButton.isChecked()){roleButton.setChecked(false);openChoiceMenu("role");}
      if(typeButton!=null&&typeButton.isChecked()){typeButton.setChecked(false);openChoiceMenu("type");}
      if(sizeButton!=null&&sizeButton.isChecked()){sizeButton.setChecked(false);openChoiceMenu("size");}
      for(Map.Entry<ButtonAPI,String> e:new ArrayList<Map.Entry<ButtonAPI,String>>(choices.entrySet()))if(e.getKey().isChecked()){String choice=e.getValue();if(!"__BACK__".equals(choice)){if("faction".equals(choiceKind))s.faction=choice;else if("role".equals(choiceKind))s.role=choice;else if("type".equals(choiceKind))s.type=choice;else if("size".equals(choiceKind))s.size=choice;}closeChoiceMenu();break;}
      if(factionButton!=null){FactionAPI f=s.faction.isEmpty()?null:Global.getSector().getFaction(s.faction);factionButton.setText(f==null?"Faction: All":f.getDisplayName());}
      if(roleButton!=null)roleButton.setText(s.role.isEmpty()?"Role: All":s.role);if(sizeButton!=null)sizeButton.setText(s.size.isEmpty()?"Size: All":s.size);if(typeButton!=null)typeButton.setText(s.type.isEmpty()?"Type: All":s.type);
      if(!fighter){s.minRange=value(4);s.maxRange=value(5);}s.minOp=value(6);s.maxOp=value(7);if(fighter){s.minCrew=value(8);s.maxCrew=value(9);}
      String now;StringBuilder b=new StringBuilder(s.faction).append('\u0001').append(s.role).append('\u0001').append(s.type).append('\u0001').append(s.size).append('\u0001');for(TextFieldAPI t:fields.values())b.append(t.getText()).append('\u0001');now=b.toString();
      if(!now.equals(previous)){previous=now;script.dirty=true;try{call(picker,"notifyFilterChanged");}catch(Exception e){Global.getLogger(FilterMod.class).warn("Unable to refresh refit filters",e);}}
    }
    String value(int i){TextFieldAPI t=fields.get(i);return t==null?"":t.getText();}
    void closeChoiceMenu(){if(choiceMenu!=null){removeUIElement(panel,choiceMenu);choiceMenu=null;}if(!mainUIVisible){panel.addUIElement(mainUI).inTL(0,0);mainUIVisible=true;}choices.clear();choiceKind=null;}
    void openChoiceMenu(String kind){try{
      if(choiceMenu!=null)closeChoiceMenu(); choiceKind=kind;
      Map<String,String> options=new LinkedHashMap<String,String>();
      if("faction".equals(kind))options.putAll(availableFactions(picker,fighter));
      else if("size".equals(kind)){options.put("Small","SMALL");options.put("Medium","MEDIUM");options.put("Large","LARGE");}
      else if("type".equals(kind)){options.put("Projectile","projectile");options.put("Beam","beam");}
      else if("role".equals(kind)){for(String role:availableRoles(picker,fighter))options.put(role,role);}
      removeUIElement(panel,mainUI);mainUIVisible=false;choiceMenu=panel.createUIElement(185,440,true);choiceMenu.addSectionHeading("SELECT "+kind.toUpperCase(Locale.ROOT),Alignment.MID,0);
      choices.put(choiceMenu.addButton("Back", "back", 168, 20, 2),"__BACK__"); choices.put(choiceMenu.addButton("All", "all", 168, 20, 2),"");
      for(Map.Entry<String,String> e:options.entrySet())choices.put(choiceMenu.addButton(e.getKey(),e.getValue(),168,20,2),e.getValue());
      if(options.isEmpty())choiceMenu.addPara("No options available",4);panel.addUIElement(choiceMenu).inTL(2,2);
    }catch(Exception e){Global.getLogger(FilterMod.class).warn("Unable to list filter options",e);closeChoiceMenu();}}
    public void positionChanged(PositionAPI p){position=p;} public void renderBelow(float a){if(position==null)return; GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS); GL11.glDisable(GL11.GL_TEXTURE_2D); GL11.glEnable(GL11.GL_BLEND); GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA); GL11.glColor4f(0.01f,0.04f,0.06f,0.96f*a); GL11.glBegin(GL11.GL_QUADS); float x=position.getX(),y=position.getY(),w=position.getWidth(),h=position.getHeight(); GL11.glVertex2f(x,y);GL11.glVertex2f(x+w,y);GL11.glVertex2f(x+w,y+h);GL11.glVertex2f(x,y+h);GL11.glEnd();GL11.glPopAttrib();} public void render(float a){} public void processInput(List<InputEventAPI> events){for(InputEventAPI e:events)if(e.isMouseDownEvent())for(TextFieldAPI t:fields.values())if(t.getPosition().containsEvent(e)){t.grabFocus();break;}} public void buttonPressed(Object id){}
  }
}





