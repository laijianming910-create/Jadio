package com.jplayer.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Song(
    val uri: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    /** Tree URI of the folder this song was imported from, if any.
     *  Refresh only adds/removes songs that came from a bound folder. */
    val sourceFolderUri: String? = null
)

data class Playlist(
    val id: String = UUID.randomUUID().toString(),
    var name: String,
    val songs: SnapshotStateList<Song> = mutableStateListOf(),
    /** Folders bound to this playlist; refresh re-scans them to sync songs. */
    val folderUris: MutableList<String> = mutableListOf(),
    /** How often this playlist is opened/played; chips sort by it. */
    var usageCount: Int = 0
)

/**
 * Playlists are kept in a small JSON file in the app's private storage.
 * The audio files themselves are never copied; we only store the
 * persistable content URI granted by the system file picker.
 */
object PlaylistStore {
    private const val FILE_NAME = "playlists.json"

    fun load(context: Context): MutableList<Playlist> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return mutableListOf(Playlist(name = "我的音乐"))
        return try {
            val array = JSONArray(file.readText())
            val result = mutableListOf<Playlist>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val songsArray = obj.optJSONArray("songs") ?: JSONArray()
                val songs = mutableListOf<Song>()
                for (j in 0 until songsArray.length()) {
                    val s = songsArray.getJSONObject(j)
                    songs.add(
                        Song(
                            uri = s.getString("uri"),
                            title = s.optString("title", "未知歌曲"),
                            artist = s.optString("artist", "未知艺术家"),
                            durationMs = s.optLong("durationMs", 0L),
                            sourceFolderUri = s.optString("sourceFolderUri").takeIf { it.isNotEmpty() }
                        )
                    )
                }
                val foldersArray = obj.optJSONArray("folderUris") ?: JSONArray()
                val folders = mutableListOf<String>()
                for (j in 0 until foldersArray.length()) {
                    foldersArray.optString(j).takeIf { it.isNotEmpty() }?.let { folders.add(it) }
                }
                result.add(
                    Playlist(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        name = obj.optString("name", "未命名歌单"),
                        songs = mutableStateListOf<Song>().apply {
                            addAll(songs.distinctBy { it.uri })
                        },
                        folderUris = folders,
                        usageCount = obj.optInt("usageCount", 0)
                    )
                )
            }
            if (result.isEmpty()) mutableListOf(Playlist(name = "我的音乐")) else result
        } catch (e: Exception) {
            mutableListOf(Playlist(name = "我的音乐"))
        }
    }

    @Synchronized
    fun save(context: Context, playlists: List<Playlist>) {
        val array = JSONArray()
        for (playlist in playlists) {
            val songsArray = JSONArray()
            for (song in playlist.songs) {
                songsArray.put(
                    JSONObject()
                        .put("uri", song.uri)
                        .put("title", song.title)
                        .put("artist", song.artist)
                        .put("durationMs", song.durationMs)
                        .put("sourceFolderUri", song.sourceFolderUri ?: "")
                )
            }
            array.put(
                JSONObject()
                    .put("id", playlist.id)
                    .put("name", playlist.name)
                    .put("songs", songsArray)
                    .put("folderUris", JSONArray(playlist.folderUris))
                    .put("usageCount", playlist.usageCount)
            )
        }
        // Write to a temp file then rename, so an interrupted save can
        // never leave a half-written playlists.json behind.
        val target = File(context.filesDir, FILE_NAME)
        val temp = File(context.filesDir, "$FILE_NAME.tmp")
        temp.writeText(array.toString())
        if (!temp.renameTo(target)) {
            target.writeText(array.toString())
            temp.delete()
        }
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
