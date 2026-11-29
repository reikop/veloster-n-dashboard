# 내비 패치: keep only the parts of dexlib2 / guava that com.veloster.navipatch reaches (scripts/build.py, dashboard).
-keep class com.veloster.navipatch.** { *; }
-dontobfuscate
-dontoptimize
-ignorewarnings
