##############################################################################
# Misale ya Waumini -- release shrinking/obfuscation rules.
#
# IMPORTANT: none of this touches app/src/main/assets/bible_swahili.sqlite
# (~18MB) or lectionary_swahili.json (~230KB) -- R8/ProGuard only process
# compiled code and app resources, never opaque data assets bundled under
# assets/. Those two files are the dominant contributor to APK size and will
# remain so no matter how aggressive these rules are; code shrinking alone
# cannot reduce a data-asset-dominated APK by much. See README "App size".
##############################################################################

# --- Aggressive optimization ------------------------------------------------
-optimizationpasses 5
-allowaccessmodification
-repackageclasses ''
-overloadaggressively
-mergeinterfacesaggressively
-flattenpackagehierarchy

# Strip Log.* calls entirely from release builds -- we don't rely on logcat
# output at runtime, so every call site (and any string-building leading
# into it) becomes dead code R8 can remove.
-assumenosideeffects class android.util.Log {
    public static *** v(...);
    public static *** d(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
    public static *** wtf(...);
}

# --- kotlinx.coroutines ------------------------------------------------------
-dontwarn kotlinx.coroutines.**

# --- kotlinx.serialization.json ----------------------------------------------
# We only use the library's own JsonObject/JsonElement tree navigation (see
# data/engine/JsonNav.kt) -- none of our own classes are annotated
# @Serializable, so no com.willykez.misale.**$$serializer classes are ever
# generated. These rules cover only the library's own internals.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- ViewModels ---------------------------------------------------------
# ViewModelProvider instantiates these reflectively by class + constructor
# signature (Application, [SavedStateHandle]) -- keep just the constructors
# so R8 can't rename or strip them out from under it. Method bodies, fields,
# and everything else in these classes remain fully shrinkable/renameable.
-keepclassmembers class com.willykez.misale.ui.**.*ViewModel {
    <init>(...);
}

# No rules are needed for our data/model classes (DayLiturgy, ReadingTab,
# etc.) or for the Bible/lectionary engine classes -- nothing reflects on
# them at runtime, so R8 is free to shrink, inline, and rename them freely.
