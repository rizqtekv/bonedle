# R8 rules for Bonedle release builds (see app/build.gradle.kts).
#
# Every library the app uses (Compose, Hilt, Room, DataStore, Navigation, kotlinx.serialization,
# Play Billing, Mobile Ads, UMP, Firebase, Install Referrer, Play Review) ships its own consumer
# rules, so only app-specific needs are listed here.

# Readable crash traces in Play Console: keep line numbers, hide source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Navigation routes are found through their kotlinx.serialization serializers.
-keep @kotlinx.serialization.Serializable class app.bonedle.** { *; }
-keepclassmembers class app.bonedle.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
