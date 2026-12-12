# =============================================================================
# Qingzhou (轻舟) R8 / ProGuard Rules
# =============================================================================

# 1. Dynamic In-Process .dex.jar Plugin SDK Contract + Kotlin stdlib (MUST NOT be obfuscated/shrunk)
-keep class com.smbbrowser.plugin.sdk.** { *; }
-keep interface com.smbbrowser.plugin.sdk.** { *; }
-keep class kotlin.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*

# 2. kotlinx.serialization (JSON models for servers, favorites, settings, GitHub Releases)
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.smbbrowser.app.**$$serializer { *; }
-keepclassmembers class com.smbbrowser.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.smbbrowser.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.smbbrowser.app.** { *; }

# 3. SMBJ (SMB2/SMB3) + DCE/RPC + BouncyCastle Security Provider
-keep class com.hierynomus.security.** { *; }
-keep class com.hierynomus.smbj.auth.** { *; }
-keep class com.hierynomus.mssmb2.** { *; }
-keep class com.hierynomus.msfscc.** { *; }
-keep class com.hierynomus.asn1.** { *; }
-keep class com.hierynomus.protocol.commons.Factory { *; }
-keep class * implements com.hierynomus.protocol.commons.Factory { *; }
-keep class * implements com.hierynomus.smbj.auth.Authenticator { *; }
-keep class com.rapid7.client.dcerpc.** { *; }
-keep class org.bouncycastle.jce.provider.** { *; }
-keep class org.bouncycastle.jcajce.provider.** { *; }
-keep class org.bouncycastle.crypto.** { *; }
-keep class net.engio.mbassy.** { *; }
-keepclassmembers class com.hierynomus.** {
    @net.engio.mbassy.listener.Handler <methods>;
}

# Suppress desktop-JVM optional references pulled transitively by smbj / dcerpc / slf4j / mbassador
-dontwarn javax.el.**
-dontwarn javax.naming.**
-dontwarn javax.security.auth.kerberos.**
-dontwarn javax.security.sasl.**
-dontwarn org.ietf.jgss.**
-dontwarn org.slf4j.**
-dontwarn org.bouncycastle.**
-dontwarn com.hierynomus.**
-dontwarn com.rapid7.**
-dontwarn java.lang.management.**

# 4. Keep readable stack traces for diagnostics
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
