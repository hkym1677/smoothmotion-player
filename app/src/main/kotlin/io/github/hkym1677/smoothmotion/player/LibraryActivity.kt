package io.github.hkym1677.smoothmotion.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import io.github.hkym1677.smoothmotion.player.databinding.ActivityLibraryBinding
import io.github.hkym1677.smoothmotion.player.databinding.ItemLibraryVideoBinding

/**
 * Home screen: the videos found on the device, grouped by folder.
 *
 * This is where the app starts. Tapping a row hands the URI to
 * [PlayerActivity]; the player itself no longer auto-plays the last file.
 */
class LibraryActivity : ComponentActivity() {

    private lateinit var binding: ActivityLibraryBinding

    /** One video row. */
    private data class VideoItem(
        val uri: Uri,
        val name: String,
        val folder: String,
        val durationMs: Long,
        val sizeBytes: Long,
    )

    private var all = emptyList<VideoItem>()

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            openPlayer(uri)
        }
    }

    private val requestPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            // Either answer is fine: the list just stays empty if denied.
            refresh()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLibraryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.pickFileButton.setOnClickListener { pickFile.launch(arrayOf("video/*")) }
        binding.grantButton.setOnClickListener {
            requestPermission.launch(arrayOf(mediaPermission()))
        }
        binding.searchBox.addTextChangedListener(SimpleTextWatcher { render() })

        refresh()
    }

    override fun onResume() {
        super.onResume()
        // Cheap on most devices; picks up files added while we were in the player.
        refresh()
    }

    private fun mediaPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasPermission(): Boolean =
        checkSelfPermission(mediaPermission()) == PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        all = if (hasPermission()) queryVideos() else emptyList()
        render()
    }

    /** Reads every video MediaStore knows about; empty when permission is missing. */
    private fun queryVideos(): List<VideoItem> {
        val out = mutableListOf<VideoItem>()
        runCatching {
            // RELATIVE_PATH only exists from API 29; older devices group by the
            // parent of the DATA path instead. Both are read defensively so a
            // missing column cannot take the whole list down.
            val hasRelativePath = Build.VERSION.SDK_INT >= 29
            @Suppress("DEPRECATION")
            val legacyPathColumn = MediaStore.Video.Media.DATA
            val projection = buildList {
                add(MediaStore.Video.Media._ID)
                add(MediaStore.Video.Media.DISPLAY_NAME)
                add(MediaStore.Video.Media.DURATION)
                add(MediaStore.Video.Media.SIZE)
                add(if (hasRelativePath) MediaStore.Video.Media.RELATIVE_PATH else legacyPathColumn)
            }.toTypedArray()
            contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null, null,
                MediaStore.Video.Media.DISPLAY_NAME + " ASC",
            )?.use { c ->
                val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val folderCol = c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                    .takeIf { it >= 0 }
                    ?: c.getColumnIndex(MediaStore.Video.Media.DATA)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val name = c.getString(nameCol) ?: continue
                    val folderRaw = if (folderCol >= 0) c.getString(folderCol) else null
                    val folder = if (hasRelativePath) {
                        folderRaw.orEmpty().trimEnd('/').substringAfterLast('/').ifEmpty { "/" }
                    } else {
                        // DATA is an absolute path; its parent's name is the folder.
                        folderRaw?.let { java.io.File(it).parentFile?.name }.orEmpty().ifEmpty { "/" }
                    }
                    out.add(
                        VideoItem(
                            uri = android.content.ContentUris.withAppendedId(
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id
                            ),
                            name = name,
                            folder = folder,
                            durationMs = c.getLong(durCol),
                            sizeBytes = c.getLong(sizeCol),
                        )
                    )
                }
            }
        }
        return out
    }

    private fun render() {
        val query = binding.searchBox.text?.toString()?.trim().orEmpty()
        val shown = if (query.isEmpty()) all
        else all.filter {
            it.name.contains(query, ignoreCase = true) || it.folder.contains(query, ignoreCase = true)
        }

        binding.countText.text = getString(R.string.library_count, shown.size)

        binding.listContainer.removeAllViews()

        if (shown.isEmpty()) {
            binding.listScroll.visibility = View.GONE
            binding.emptyBox.visibility = View.VISIBLE
            if (hasPermission()) {
                binding.emptyTitle.setText(R.string.library_empty)
                binding.emptyHint.setText(R.string.library_empty_hint)
                binding.grantButton.visibility = View.GONE
            } else {
                binding.emptyTitle.setText(R.string.library_empty)
                binding.emptyHint.setText(R.string.library_permission_request)
                binding.grantButton.visibility = View.VISIBLE
            }
            return
        }

        binding.listScroll.visibility = View.VISIBLE
        binding.emptyBox.visibility = View.GONE

        val inflater = LayoutInflater.from(this)
        // Folder groups in name order, videos in name order (already queried ASC).
        shown.groupBy { it.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (folder, items) ->
            val header = inflater.inflate(R.layout.item_library_folder, binding.listContainer, false) as TextView
            header.text = folder
            binding.listContainer.addView(header)

            items.forEach { item ->
                val row = ItemLibraryVideoBinding.inflate(inflater, binding.listContainer, false)
                row.videoName.text = item.name
                row.videoMeta.text = buildMetadata(item)
                row.root.setOnClickListener { openPlayer(item.uri) }
                binding.listContainer.addView(row.root)
            }
        }
    }

    private fun buildMetadata(item: VideoItem): String {
        val parts = mutableListOf<String>()
        if (item.durationMs > 0) parts.add(formatDuration(item.durationMs))
        if (item.sizeBytes > 0) parts.add(formatSize(item.sizeBytes))
        return parts.joinToString("  ·  ")
    }

    private fun formatDuration(ms: Long): String {
        val totalSeconds = ms / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
        else String.format("%02d:%02d", m, s)
    }

    private fun formatSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024) String.format("%.1f GB", mb / 1024) else String.format("%.0f MB", mb)
    }

    private fun openPlayer(uri: Uri) {
        val intent = Intent(this, PlayerActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(uri)
        startActivity(intent)
    }
}

/** Minimal text watcher so the library needs no extra dependency. */
private class SimpleTextWatcher(private val onChanged: () -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    override fun afterTextChanged(s: android.text.Editable?) = onChanged()
}