# Add project specific ProGuard rules here.
# Keep Room, OkHttp, Compose
-keep class de.meinstundenplan.app.data.local.** { *; }
-dontwarn org.xmlpull.v1.**
