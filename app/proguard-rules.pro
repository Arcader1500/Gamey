# Gamey - 100% Offline Mini-Games Hub
# Keep MiniGame implementations registered in GameRegistry if minification is enabled.
-keep class com.gamey.offline.registry.** { *; }
-keep class * implements com.gamey.offline.registry.MiniGame { *; }
