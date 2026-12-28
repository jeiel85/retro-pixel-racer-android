# libGDX: its native code looks these up by name, and it names desktop classes that Android does not have.
-keep class com.badlogic.gdx.utils.GdxRuntimeException { *; }
-keepclassmembers class com.badlogic.gdx.backends.android.** { public <init>(...); }
-dontwarn com.badlogic.gdx.backends.android.AndroidFragmentApplication
