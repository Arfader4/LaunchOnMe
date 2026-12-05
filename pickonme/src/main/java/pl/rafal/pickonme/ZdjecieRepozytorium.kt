package pl.rafal.pickonme

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

data class ZdjecieItem(
    val id: Long,
    val uri: Uri,
    val nazwa: String,
    val rozmiarBajty: Long,
    val folder: String
)

fun formatujRozmiar(bajty: Long): String {
    val kb = bajty / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}

class ZdjecieRepozytorium(private val context: Context) {

    suspend fun pobierzWszystkieZdjecia(): List<ZdjecieItem> = withContext(Dispatchers.IO) {
        val listaZdjec = mutableListOf<ZdjecieItem>()

        val kolekcja = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projekcja = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )
        val sortowanie = "${MediaStore.Images.Media.DATE_ADDED} DESC"

        context.contentResolver.query(
            kolekcja,
            projekcja,
            null,
            null,
            sortowanie
        )?.use { cursor ->
            val kolumnaId = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val kolumnaNazwa = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val kolumnaRozmiar = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val kolumnaFolder = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(kolumnaId)
                val nazwa = cursor.getString(kolumnaNazwa) ?: "Bez nazwy"
                val rozmiar = cursor.getLong(kolumnaRozmiar)
                val folder = cursor.getString(kolumnaFolder) ?: "Inne"
                val contentUri = ContentUris.withAppendedId(kolekcja, id)

                listaZdjec.add(ZdjecieItem(id, contentUri, nazwa, rozmiar, folder))
            }
        }
        return@withContext listaZdjec
    }
}
