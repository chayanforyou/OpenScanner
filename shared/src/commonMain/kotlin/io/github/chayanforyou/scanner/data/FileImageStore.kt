package io.github.chayanforyou.scanner.data

import io.github.chayanforyou.scanner.domain.repository.IdGenerator
import io.github.chayanforyou.scanner.domain.repository.ImageStore
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

/** Absolute directories the platform gives us: [files] is durable, [cache] may be cleared by the system. */
class StorageRoots(val files: String, val cache: String)

class FileImageStore(
    roots: StorageRoots,
    private val fs: FileSystem,
    private val ids: IdGenerator,
) : ImageStore {
    private val library = roots.files.toPath() / "library"
    private val previews = roots.cache.toPath() / "previews"
    private val exports = roots.cache.toPath() / "exports"

    override fun newOriginalPath(documentId: String, pageId: String) = pageFile(documentId, "${pageId}_original.jpg")

    override fun newRenderPath(documentId: String, pageId: String) =
        pageFile(documentId, "${pageId}_page_${ids.newId().take(8)}.jpg")

    override fun newThumbnailPath(documentId: String, pageId: String) =
        pageFile(documentId, "${pageId}_thumb_${ids.newId().take(8)}.jpg")

    override fun previewPath(name: String) = child(previews, name)

    override fun exportPath(fileName: String) = child(exports, fileName)

    override fun read(path: String): ByteArray = fs.read(path.toPath()) { readByteArray() }

    override fun write(path: String, bytes: ByteArray) {
        fs.write(path.toPath()) { write(bytes) }
    }

    override suspend fun writeInParts(path: String, writeAll: suspend (write: (ByteArray) -> Unit) -> Unit) =
        fs.write(path.toPath()) { writeAll { write(it) } }

    override fun size(path: String): Long = fs.metadataOrNull(path.toPath())?.size ?: -1

    override fun delete(path: String) = fs.delete(path.toPath(), mustExist = false)

    override fun clearPreviews() = fs.deleteRecursively(previews, mustExist = false)

    override fun clearExports() = fs.deleteRecursively(exports, mustExist = false)

    fun deleteDocument(documentId: String) = fs.deleteRecursively(library / documentId, mustExist = false)

    fun toStored(absolute: String): String = absolute.toPath().relativeTo(library).toString()

    fun toAbsolute(stored: String): String = (library / stored).toString()

    private fun pageFile(documentId: String, name: String) = child(library / documentId, name)

    private fun child(dir: Path, name: String): String {
        fs.createDirectories(dir)
        return (dir / name).toString()
    }
}
