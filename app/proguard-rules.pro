# Room / WorkManager keep rules (generated code is referenced reflectively in places)
-keep class * extends androidx.room.RoomDatabase { <init>(...); }
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-dontwarn androidx.work.**
