# OriginGlass R8 Full-Mode Obfuscation & Shrinking Rules
# Author: Rakibul Islam Rifat / Black Rose (Fyndae)
# Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.

-repackageclasses 'io.fyndae.originglass.o'
-allowaccessmodification
-overloadaggressively
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod

# Xposed Entry & Manifest Components
-keep public class io.fyndae.originglass.ModuleEntry {
    public <init>();
    public *;
}
-keep public class io.fyndae.originglass.SettingsActivity {
    public <init>();
    public *;
    protected *;
}
-keep public class io.github.libxposed.service.XposedProvider { *; }
-keep class io.github.libxposed.** { *; }

# Keep DexKit & JNI native callbacks
-keep class org.luckypray.dexkit.** { *; }
-keepclasseswithmembers,includedescriptorclasses class org.luckypray.dexkit.** {
    native <methods>;
}

-dontwarn org.jetbrains.annotations.**
-dontwarn kotlin.**
-dontwarn java.lang.invoke.LambdaMetafactory
-dontwarn java.lang.invoke.StringConcatFactory
-dontwarn android.view.CompositionSamplingListener
-dontwarn androidx.annotation.**
-dontwarn io.github.libxposed.annotation.**
-dontwarn io.github.libxposed.api.**
-dontwarn android.view.VivoViewImpl
-dontwarn android.view.blur.**
-dontwarn com.vivo.**
