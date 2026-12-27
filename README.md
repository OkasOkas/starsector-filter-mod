# Starsector Filter Mod — experimental prototype

Target: Starsector 0.98a-RC8. Built against the local game API with Java 8 bytecode. No helper mod dependency is declared.

This is an untested prototype, not a finished release. It uses reflection into the vanilla picker, based on the public CC0 filter integration approach in Sztarek's Refit Filters Weapon Class fork (https://github.com/Sztarek/starsector-refit-filter-mod), itself based on Starficz's Refit Filters. It must be validated in game before normal use.

Current controls use text entry rather than the requested finished dropdowns. Range and OP are inclusive min/max; blank means unbounded. Crew reads hull minimum crew per fighter. The faction text filter checks faction known-item sets; these overlap and are not a definitive item origin. Weapon range uses the spec range. Equipment OP uses API calls without ship-specific stats and must be verified. The role/type classifiers are basic string matching. The world-return reset, panel position, text focus, filter refresh, modified stats and compatibility have not been tested. No assurance is made that the panel or filters work correctly.

Build: compile `src` for Java 8 with starfarer.api.jar, starfarer_obf.jar, lwjgl.jar and log4j on the classpath; place compiled classes into `jars/StarsectorFilterMod.jar`. The file is already compiled against the user's installed API.

