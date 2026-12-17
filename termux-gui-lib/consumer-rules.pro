# Built-in Termux:GUI (upstream app/proguard-rules.pro). Upstream's -dontobfuscate and -print* options are
# global and are left out on purpose; only the keep rules the plugin needs are carried over.
-keep class com.termux.gui.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-keep class kotlinx.coroutines.CoroutineExceptionHandler
-keep class kotlinx.coroutines.internal.MainDispatcherFactory
-dontwarn javax.annotation.concurrent.GuardedBy
-dontwarn com.google.errorprone.annotations.Immutable
