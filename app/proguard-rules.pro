-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
}
# Room, DataStore and backups store enum names as strings.
-keep class app.ouilearn.** extends java.lang.Enum { *; }
# Reproducible builds (F-Droid checks its build against the released APK). Without this rule,
# R8 narrowed the last parameter of this coroutines helper from Continuation to ContinuationImpl in
# about one run in four, so two clean builds of one commit gave different classes.dex files. Don't
# change or remove it without review: rerun R8 ten times or more and compare the dex, as
# MAINTAINING.md (F-Droid) describes. tools/check_repo.py fails if the rule is missing, and the
# release build fails if it keeps nothing (app/build.gradle.kts).
-keep,allowobfuscation class kotlinx.coroutines.flow.FlowKt__LimitKt {
    *** *emitAbort*(...);
}
