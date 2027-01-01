# Navigation reads the route classes by name. Everything else ships its own rules.
-keepnames class com.jodmdia.bowlsmeasure.nav.** { *; }

# Readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
