# Starsector Filter Mod

Experimental refit and ship market filters for Starsector 0.98a-RC8. The integration is under development and has not yet been verified in-game after the latest changes.

Manufacturer and size options are built from the current picker contents, taking the other filters into account. Weapons use their own manufacturer/design type; fighter wings use their fighter hull manufacturer. Missing values are shown as Common / unknown. This filter does not infer ownership from faction usage.

Weapon range, fighter wing range, OP, and fighter crew use inclusive two-handle sliders. Each slider starts at zero and its maximum is calculated from the current vanilla picker list before these filters. Range handles move in increments of 50; OP and crew move in increments of 1. The current maximum remains reachable even if it is not a multiple of the step. With a handle selected, the left and right arrow keys adjust it by one step; Shift adjusts by ten steps. Roles, size, weapon type, damage type, and manufacturers support multiple selected options; choices within a category use OR, while different categories use AND. Fighter crew currently uses the hull's minimum crew per fighter. Weapon range uses the base specification; OP does not yet incorporate ship-specific bonuses. Further in-game work is needed to validate panel placement, keyboard input, vanilla list restoration, and menu lifecycle.

## Ship market

The buy/sell ship grid offers multi-select Class and Manufacturer filters. Class corresponds to frigate, destroyer, cruiser, capital and other available hull sizes. Manufacturer uses the ship's design type. Filters operate on displayed rows, without moving ships into temporary inventory. The market UI integration has not yet been validated in-game.

## Build

Install a JDK with `javac` and `jar` on PATH. Run `powershell -ExecutionPolicy Bypass -File .\build.ps1 -StarsectorPath "E:\SSD Games\Starsector"`. Change the path if needed. Compiled files and the JAR are generated locally and excluded from Git.

Picker integration is informed by the CC0 filter code in [Refit Filters Weapon Class](https://github.com/Sztarek/starsector-refit-filter-mod), based on Starficz's Refit Filters. No third-party runtime library is currently required.







