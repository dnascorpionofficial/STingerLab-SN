-repackageclasses
-allowaccessmodification
-overloadaggressively
-renamesourcefileattribute
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    static void checkNotNullParameter(java.lang.Object, java.lang.String);
    static void checkNotNullExpressionValue(java.lang.Object, java.lang.String);
    static void checkParameterIsNotNull(java.lang.Object, java.lang.String);
    static void checkExpressionValueIsNotNull(java.lang.Object, java.lang.String);
}

-keep class * extends com.topjohnwu.superuser.Shell$Initializer {
    <init>();
}

-keep class org.commonmark.internal.util.Html5Entities { *; }
