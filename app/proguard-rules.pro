# эти модели сохраняются в json, поэтому имена полей должны пережить обфускацию
-keep class com.example.playlistmaker.Track { *; }
-keep class com.example.playlistmaker.network.TrackDto { *; }
-keep class com.example.playlistmaker.network.SearchResponse { *; }
