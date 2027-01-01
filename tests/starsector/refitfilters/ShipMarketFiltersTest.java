package starsector.refitfilters;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import java.lang.reflect.Proxy;
import java.util.*;

public class ShipMarketFiltersTest {
  public static class Row {final FleetMemberAPI member;Row(FleetMemberAPI member){this.member=member;}public FleetMemberAPI getMember(){return member;}}
  public static class Grid {final List<Object> rows=new ArrayList<Object>();int collapsed;public void removeItem(Object row){rows.remove(row);}public void collapseEmptySlots(){collapsed++;}}
  public static class Panel {final Grid grid;final List<Object> original;Panel(Grid grid,List<Object> original){this.grid=grid;this.original=original;}public void updateListContents(){grid.rows.clear();grid.rows.addAll(original);}}
  static FleetMemberAPI ship(final ShipAPI.HullSize size,final String maker){
    ShipHullSpecAPI hull=(ShipHullSpecAPI)Proxy.newProxyInstance(ShipHullSpecAPI.class.getClassLoader(),new Class<?>[]{ShipHullSpecAPI.class},(p,m,a)->{
      if(m.getName().equals("getHullSize"))return size;if(m.getName().equals("getManufacturer"))return maker;
      if(m.getReturnType()==boolean.class)return false;if(m.getReturnType()==float.class)return 0f;if(m.getReturnType()==int.class)return 0;return null;
    });
    return (FleetMemberAPI)Proxy.newProxyInstance(FleetMemberAPI.class.getClassLoader(),new Class<?>[]{FleetMemberAPI.class},(p,m,a)->{
      if(m.getName().equals("getHullSpec"))return hull;
      if(m.getReturnType()==boolean.class)return false;if(m.getReturnType()==float.class)return 0f;if(m.getReturnType()==int.class)return 0;return null;
    });
  }
  static void require(boolean value,String message){if(!value)throw new AssertionError(message);}
  public static void main(String[] args) throws Exception {
    FleetMemberAPI frigate=ship(ShipAPI.HullSize.FRIGATE,"Low Tech"), cruiser=ship(ShipAPI.HullSize.CRUISER,"High Tech"), capital=ship(ShipAPI.HullSize.CAPITAL_SHIP,"Low Tech");
    List<FleetMemberAPI> inventory=new ArrayList<FleetMemberAPI>(Arrays.asList(frigate,cruiser,capital));
    Row first=new Row(frigate),second=new Row(cruiser),third=new Row(capital);Object other=new Object();Grid grid=new Grid();grid.rows.addAll(Arrays.<Object>asList(first,second,third,other));
    ShipMarketFilters.State state=new ShipMarketFilters.State();state.classes.add("FRIGATE");state.classes.add("CAPITAL_SHIP");state.manufacturers.add("Low Tech");
    List<Object> hidden=ShipMarketFilters.rowsToHide(new ArrayList<Object>(grid.rows),state);require(hidden.equals(Arrays.<Object>asList(second)),"multiple classes should be OR and manufacturer should be AND");
    ShipMarketFilters.removeDisplayRows(grid,hidden);require(grid.rows.equals(Arrays.<Object>asList(first,third,other)),"only unmatched ship rows should be hidden");
    require(inventory.equals(Arrays.asList(frigate,cruiser,capital)),"filtering must not remove, reorder or mutate fleet or market inventory");
    require(grid.collapsed==1,"hidden slots should be collapsed");
    ShipMarketFilters.restoreDisplay(new Panel(grid,Arrays.<Object>asList(first,second,third,other)));require(grid.rows.equals(Arrays.<Object>asList(first,second,third,other)),"native UI refresh should restore original rows when filters change or the market closes");
    state.clear();require(state.classes.isEmpty()&&state.manufacturers.isEmpty(),"clear should reset selections");
    require(ShipMarketFilters.rowsToHide(Arrays.<Object>asList(first,second,third,other),state).isEmpty(),"cleared filters should show all rows");
    require("Capital".equals(ShipMarketFilters.classLabel("CAPITAL_SHIP")),"capital ships should be clearly labeled");
    System.out.println("Ship market filter tests passed");
  }
}
