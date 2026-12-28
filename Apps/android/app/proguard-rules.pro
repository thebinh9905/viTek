# Preserve JNI entry points and model classes called from libvitek_jni.so
-keep class io.github.thebinh9905.vitek.core.VitekCoreBridge { *; }
-keep class io.github.thebinh9905.vitek.core.VitekCoreBridge$* { *; }
