# Preserve line number information for readable crash diagnostics.
-keepattributes SourceFile,LineNumberTable

# Preserve enum names persisted in DataStore preferences (looked up via Enum.name).
-keepclassmembers enum com.cnpstar.framesafe.model.PlatformMode {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}

-keepclassmembers enum com.cnpstar.framesafe.model.OverlayVisualMode {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}
