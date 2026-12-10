-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
}
# Room, DataStore and backups store enum names as strings.
-keep class app.ouilearn.** extends java.lang.Enum { *; }
