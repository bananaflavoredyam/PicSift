package com.bananaflavoredyam.picsift

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import java.time.Instant
import java.time.ZoneId

/** 휴대폰 갤러리(MediaStore)에서 사진과 동영상 목록을 읽어요. */
class MediaRepository(private val context: Context) {

    private val imageCollection: Uri =
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    private val videoCollection: Uri =
        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)

    fun loadAll(): List<MediaItem> {
        val out = ArrayList<MediaItem>()
        val zone = ZoneId.systemDefault()
        query(imageCollection, isVideo = false, zone = zone, out = out)
        query(videoCollection, isVideo = true, zone = zone, out = out)
        return out
    }

    private fun query(collection: Uri, isVideo: Boolean, zone: ZoneId, out: MutableList<MediaItem>) {
        val columns = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.SIZE,
        )
        if (isVideo) columns.add(MediaStore.MediaColumns.DURATION)

        context.contentResolver.query(collection, columns.toTypedArray(), null, null, null)?.use { c ->
            val idCol = c.getColumnIndex(MediaStore.MediaColumns._ID)
            val bucketIdCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val takenCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_TAKEN)
            val modifiedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val addedCol = c.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val durationCol = if (isVideo) c.getColumnIndex(MediaStore.MediaColumns.DURATION) else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val taken = c.longOrZero(takenCol)
                val modified = c.longOrZero(modifiedCol) * 1000L
                val added = c.longOrZero(addedCol) * 1000L
                val date = when {
                    taken > 0 -> taken
                    modified > 0 -> modified
                    else -> added
                }
                val local = Instant.ofEpochMilli(date).atZone(zone).toLocalDate()
                val bucketName = if (bucketNameCol < 0 || c.isNull(bucketNameCol)) {
                    "이름 없음"
                } else {
                    c.getString(bucketNameCol)
                }
                out.add(
                    MediaItem(
                        id = id,
                        uri = ContentUris.withAppendedId(collection, id),
                        isVideo = isVideo,
                        bucketId = c.longOrZero(bucketIdCol),
                        bucketName = bucketName,
                        dateMillis = date,
                        year = local.year,
                        month = local.monthValue,
                        epochDay = local.toEpochDay(),
                        size = c.longOrZero(sizeCol),
                        durationMs = c.longOrZero(durationCol),
                    )
                )
            }
        }
    }

    /** 휴대폰 휴지통(30일 뒤 자동 삭제)에 들어 있는 항목 */
    fun loadTrashed(): List<MediaTarget> {
        val out = ArrayList<MediaTarget>()
        val args = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
        }
        val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.SIZE)
        for (collection in listOf(imageCollection, videoCollection)) {
            context.contentResolver.query(collection, projection, args, null)?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.MediaColumns._ID)
                val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    out.add(MediaTarget(id, ContentUris.withAppendedId(collection, id), c.longOrZero(sizeCol)))
                }
            }
        }
        return out
    }
}

private fun Cursor.longOrZero(column: Int): Long =
    if (column < 0 || isNull(column)) 0L else getLong(column)
