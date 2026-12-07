# Keep Compose & TV Material runtime classes safe under R8
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn android.app.usage.StorageStatsManager
-dontwarn android.os.PowerManager
