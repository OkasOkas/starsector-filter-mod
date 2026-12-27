# Starsector Filter Mod

Experimental refit screen filters for Starsector 0.98a-RC8. The integration is under development and has not yet been verified in-game after the latest changes.

The faction list is built from the currently listed equipment, player cargo, and accessible storage at the current market. Faction membership uses factions' known-equipment lists; these can overlap and do not necessarily identify the item's original creator or exclusive faction.

Weapon range, OP, and fighter crew use inclusive two-handle sliders. Each slider starts at zero and its maximum is calculated from the current vanilla picker list before these filters. With a handle selected, the left and right arrow keys adjust it by one; Shift adjusts by ten. Roles, size, type, and factions support multiple selected options; choices within a category use OR, while different categories use AND. Fighter crew currently uses the hull's minimum crew per fighter. Weapon range uses the base specification; OP does not yet incorporate ship-specific bonuses. Further in-game work is needed to validate panel placement, keyboard input, vanilla list restoration, and menu lifecycle.

## Build

Install a JDK with `javac` and `jar` on PATH. Run `powershell -ExecutionPolicy Bypass -File .\build.ps1 -StarsectorPath "E:\SSD Games\Starsector"`. Change the path if needed. Compiled files and the JAR are generated locally and excluded from Git.

Picker integration is informed by the CC0 filter code in [Refit Filters Weapon Class](https://github.com/Sztarek/starsector-refit-filter-mod), based on Starficz's Refit Filters. No third-party runtime library is currently required.

