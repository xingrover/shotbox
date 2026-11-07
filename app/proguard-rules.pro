# Default ProGuard rules for the ShotBox app.
# Keep Room generated implementations and entity field names.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
