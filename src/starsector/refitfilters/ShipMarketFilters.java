package starsector.refitfilters;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.CustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.*;
import java.util.*;
import org.lwjgl.opengl.GL11;

/** Filters market fleet rows only. FleetData and submarket cargo are never modified. */
public final class ShipMarketFilters implements EveryFrameScript {
  static final class State {
    final Set<String> classes=new LinkedHashSet<String>();
    final Set<String> manufacturers=new LinkedHashSet<String>();
    int revision;
    void clear(){if(!classes.isEmpty()||!manufacturers.isEmpty()){classes.clear();manufacturers.clear();revision++;}}
  }
  final State state=new State();
  final Map<Object,Controller> controllers=new IdentityHashMap<Object,Controller>();
  long nextCheck;
  public boolean isDone(){return false;}
  public boolean runWhilePaused(){return true;}

  public void advance(float amount){
    try {
      if(Global.getSector().getCampaignUI().getCurrentCoreTab()!=CoreUITabId.FLEET){
        detachAll();
        if(Global.getSector().getCampaignUI().getCurrentCoreTab()==null&&!Global.getSector().getCampaignUI().isShowingDialog())state.clear();
        return;
      }
      long now=System.nanoTime();if(now<nextCheck)return;nextCheck=now+200000000L;
      Object screen=FilterMod.call(Global.getSector().getCampaignUI(),"getScreenPanel");
      if(!(screen instanceof UIPanelAPI))return;
      List<Object> panels=new ArrayList<Object>();findTradePanels(screen,panels,new IdentityHashMap<Object,Boolean>(),0);
      Set<Object> current=Collections.newSetFromMap(new IdentityHashMap<Object,Boolean>());current.addAll(panels);
      for(Object old:new ArrayList<Object>(controllers.keySet()))if(!current.contains(old)){controllers.remove(old).detach();}
      for(Object panel:panels){Controller controller=controllers.get(panel);if(controller==null){controller=new Controller((UIPanelAPI)screen,(UIPanelAPI)panel,state);controllers.put(panel,controller);}controller.update();}
    } catch(Throwable error){Global.getLogger(ShipMarketFilters.class).warn("Ship market filters unavailable",error);detachAll();nextCheck=System.nanoTime()+10000000000L;}
  }
  void detachAll(){for(Controller c:controllers.values())c.detach();controllers.clear();}
  static void findTradePanels(Object node,List<Object> result,IdentityHashMap<Object,Boolean> seen,int depth) throws Exception {
    if(node==null||depth>16||seen.put(node,Boolean.TRUE)!=null)return;
    if(node instanceof UIPanelAPI&&FilterMod.method(node,"getSubmarket",0)!=null&&FilterMod.method(node,"getFleetData",0)!=null&&FilterMod.method(node,"getList",0)!=null&&FilterMod.method(node,"updateListContents",0)!=null&&FilterMod.call(node,"getSubmarket")!=null){result.add(node);return;}
    Object children=FilterMod.call(node,"getChildrenCopy");if(children instanceof Iterable)for(Object child:(Iterable<?>)children)findTradePanels(child,result,seen,depth+1);
  }
  static String shipClass(FleetMemberAPI member){ShipHullSpecAPI hull=member.getHullSpec();return hull==null||hull.getHullSize()==null?"UNKNOWN":hull.getHullSize().name();}
  static String manufacturer(FleetMemberAPI member){ShipHullSpecAPI hull=member.getHullSpec();return FilterMod.manufacturerKey(hull==null?null:hull.getManufacturer());}
  static boolean matches(FleetMemberAPI member,State state,String ignored){return ("class".equals(ignored)||FilterMod.matchesAny(shipClass(member),state.classes))&&("manufacturer".equals(ignored)||FilterMod.matchesAny(manufacturer(member),state.manufacturers));}
  static String classLabel(String value){if("CAPITAL_SHIP".equals(value))return "Capital";if("CRUISER".equals(value))return "Cruiser";if("DESTROYER".equals(value))return "Destroyer";if("FRIGATE".equals(value))return "Frigate";if("FIGHTER".equals(value))return "Fighter";return "Other";}
  static List<Object> rowsToHide(List<?> rows,State state) throws Exception {List<Object> hidden=new ArrayList<Object>();for(Object row:rows){Object member=FilterMod.call(row,"getMember");if(member instanceof FleetMemberAPI&&!matches((FleetMemberAPI)member,state,""))hidden.add(row);}return hidden;}
  static void removeDisplayRows(Object grid,List<Object> hidden) throws Exception {for(Object row:hidden)FilterMod.call(grid,"removeItem",row);if(!hidden.isEmpty())FilterMod.call(grid,"collapseEmptySlots");}
  static void restoreDisplay(Object panel) throws Exception {if(FilterMod.method(panel,"updateListContents",0)==null)throw new IllegalStateException("Ship grid refresh is unavailable");FilterMod.call(panel,"updateListContents");}

  static final class Controller {
    final UIPanelAPI root,panel;final State state;final Set<String> availableClasses=new HashSet<String>();final Set<String> availableManufacturers=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
    CustomPanelAPI view;Object lastGrid;long lastFingerprint=Long.MIN_VALUE;int lastRevision=-1;
    Controller(UIPanelAPI root,UIPanelAPI panel,State state){this.root=root;this.panel=panel;this.state=state;view=createView(this);}
    void detach(){if(lastGrid!=null){try{restoreDisplay(panel);}catch(Exception error){Global.getLogger(ShipMarketFilters.class).warn("Unable to restore ship list UI",error);}lastGrid=null;}if(view!=null){root.removeComponent(view);view=null;}}
    void refresh() throws Exception {restoreDisplay(panel);lastFingerprint=Long.MIN_VALUE;}
    void update() throws Exception {
      if(lastRevision!=state.revision){if(lastRevision>=0)refresh();lastRevision=state.revision;}
      Object grid=FilterMod.call(panel,"getList"), raw=FilterMod.call(grid,"getItems"), fleet=FilterMod.call(panel,"getFleetData");
      if(!(raw instanceof List)||!(fleet instanceof FleetDataAPI))return;
      List<?> rows=new ArrayList<Object>((List<?>)raw);long fingerprint=rows.size();for(Object row:rows)fingerprint=fingerprint*31+System.identityHashCode(row);
      if(grid==lastGrid&&fingerprint==lastFingerprint)return;
      availableClasses.clear();availableManufacturers.clear();
      for(FleetMemberAPI member:((FleetDataAPI)fleet).getMembersListCopy()){
        if(matches(member,state,"class"))availableClasses.add(shipClass(member));
        if(matches(member,state,"manufacturer"))availableManufacturers.add(manufacturer(member));
      }
      List<Object> hidden=rowsToHide(rows,state);
      try{removeDisplayRows(grid,hidden);}
      catch(Exception failure){refresh();throw failure;}
      Object remaining=FilterMod.call(grid,"getItems");lastFingerprint=0;
      if(remaining instanceof List){List<?> visible=(List<?>)remaining;lastFingerprint=visible.size();for(Object row:visible)lastFingerprint=lastFingerprint*31+System.identityHashCode(row);}
      lastGrid=grid;
    }
  }
  static CustomPanelAPI createView(Controller controller){
    ShipUI plugin=new ShipUI(controller);CustomPanelAPI panel=Global.getSettings().createCustom(190,145,plugin);plugin.panel=panel;
    TooltipMakerAPI ui=panel.createUIElement(190,145,false);ui.addSectionHeading("SHIP FILTERS",Global.getSettings().getBasePlayerColor(),new java.awt.Color(8,20,24),Alignment.MID,0);
    ui.addPara("Class",3);plugin.classButton=button(ui,"Class: All","class");
    ui.addPara("Manufacturer",3);plugin.manufacturerButton=button(ui,"Maker: All","manufacturer");
    plugin.clear=button(ui,"CLEAR","clear");plugin.main=ui;panel.addUIElement(ui).inTL(0,0);
    float right=controller.panel.getPosition().getX()+controller.panel.getPosition().getWidth();
    if(right+190<=Global.getSettings().getScreenWidth())controller.root.addComponent(panel).rightOfTop(controller.panel,0);
    else if(controller.panel.getPosition().getX()>=190)controller.root.addComponent(panel).leftOfTop(controller.panel,0);
    else controller.root.addComponent(panel).inTR(8,8);
    return panel;
  }
  static ButtonAPI button(TooltipMakerAPI ui,String label,String id){java.awt.Color base=Global.getSettings().getBasePlayerColor();return ui.addButton(label,id,base,base.darker().darker().darker(),Alignment.MID,CutStyle.NONE,170,20,2);}

  static final class ShipUI implements CustomUIPanelPlugin {
    final Controller controller;CustomPanelAPI panel;TooltipMakerAPI main,menu;boolean mainVisible=true;ButtonAPI classButton,manufacturerButton,clear,done,all;String kind;PositionAPI position;final Map<ButtonAPI,String> choices=new LinkedHashMap<ButtonAPI,String>();
    ShipUI(Controller controller){this.controller=controller;}
    Set<String> selected(){return "class".equals(kind)?controller.state.classes:controller.state.manufacturers;}
    String caption(String label,Set<String> values){if(values.isEmpty())return label+": All";if(values.size()>1)return label+": "+values.size()+" selected";String value=values.iterator().next();return "Class".equals(label)?classLabel(value):value;}
    public void advance(float dt){
      if(clear!=null&&clear.isChecked()){clear.setChecked(false);controller.state.clear();closeMenu();}
      if(classButton!=null&&classButton.isChecked()){classButton.setChecked(false);openMenu("class");}
      if(manufacturerButton!=null&&manufacturerButton.isChecked()){manufacturerButton.setChecked(false);openMenu("manufacturer");}
      if(menu!=null){if(done.isChecked()){done.setChecked(false);closeMenu();}else if(all.isChecked()){all.setChecked(false);if(!selected().isEmpty()){selected().clear();controller.state.revision++;}for(ButtonAPI b:choices.keySet())b.setChecked(false);}else{Set<String> selected=selected();boolean changed=false;for(Map.Entry<ButtonAPI,String> e:choices.entrySet())changed|=e.getKey().isChecked()?selected.add(e.getValue()):selected.remove(e.getValue());if(changed)controller.state.revision++;}}
      if(classButton!=null)classButton.setText(caption("Class",controller.state.classes));if(manufacturerButton!=null)manufacturerButton.setText(caption("Maker",controller.state.manufacturers));
    }
    void closeMenu(){if(menu!=null){FilterMod.removeUIElement(panel,menu);menu=null;}if(!mainVisible){panel.getPosition().setSize(190,145);panel.addUIElement(main).inTL(0,0);mainVisible=true;}choices.clear();kind=null;done=null;all=null;}
    void openMenu(String kind){try{
      if(menu!=null)closeMenu();this.kind=kind;Map<String,String> options=new LinkedHashMap<String,String>();
      if("class".equals(kind)){for(String value:Arrays.asList("FRIGATE","DESTROYER","CRUISER","CAPITAL_SHIP","FIGHTER","DEFAULT","UNKNOWN"))if(controller.availableClasses.contains(value))options.put(classLabel(value),value);}
      else for(String value:controller.availableManufacturers)options.put(value,value);
      FilterMod.removeUIElement(panel,main);mainVisible=false;menu=panel.createUIElement(185,240,true);menu.addSectionHeading("SELECT "+("class".equals(kind)?"CLASS":"MANUFACTURER"),Global.getSettings().getBasePlayerColor(),new java.awt.Color(8,20,24),Alignment.MID,0);
      done=button(menu,"Done","done");all=button(menu,"Select all","all");
      for(Map.Entry<String,String> e:options.entrySet()){java.awt.Color color=Global.getSettings().getBasePlayerColor();ButtonAPI b=menu.addAreaCheckbox(e.getKey(),e.getValue(),color,color.darker().darker(),color,168,20,2);b.setChecked(selected().contains(e.getValue()));choices.put(b,e.getValue());}
      if(options.isEmpty())menu.addPara("No options available",4);panel.getPosition().setSize(190,250);panel.addUIElement(menu).inTL(2,2);
    }catch(Exception error){Global.getLogger(ShipMarketFilters.class).warn("Unable to open ship filters",error);closeMenu();}}
    public void positionChanged(PositionAPI p){position=p;}
    public void renderBelow(float alpha){if(position==null)return;GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);GL11.glDisable(GL11.GL_TEXTURE_2D);GL11.glEnable(GL11.GL_BLEND);GL11.glBlendFunc(GL11.GL_SRC_ALPHA,GL11.GL_ONE_MINUS_SRC_ALPHA);float x=position.getX(),y=position.getY(),w=position.getWidth(),h=position.getHeight();GL11.glColor4f(.01f,.03f,.04f,.97f*alpha);GL11.glRectf(x,y,x+w,y+h);java.awt.Color c=Global.getSettings().getBasePlayerColor();GL11.glColor4f(c.getRed()/255f,c.getGreen()/255f,c.getBlue()/255f,.75f*alpha);GL11.glRectf(x,y,x+1,y+h);GL11.glRectf(x+w-1,y,x+w,y+h);GL11.glRectf(x,y,x+w,y+1);GL11.glRectf(x,y+h-1,x+w,y+h);GL11.glPopAttrib();}
    public void render(float alpha){}public void processInput(List<InputEventAPI> events){}public void buttonPressed(Object id){}
  }
}
