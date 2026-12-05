package br.com.estrelacast

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

data class AudioTrack(
    val uri: Uri,
    val name: String,
    val folderName: String
)

data class RotationFolder(
    val id: String,
    val name: String,
    val treeUri: Uri,
    val allTracks: MutableList<AudioTrack> = mutableListOf(),
    val unplayedQueue: MutableList<AudioTrack> = mutableListOf(),
    var lastPlayedUri: Uri? = null
)

class FolderRotationEngine(private val context: Context) {

    val sequence = mutableListOf<RotationFolder>()
    var currentStepIndex: Int = 0
        private set

    fun addFolderToSequence(treeUri: Uri): RotationFolder? {
        val docDir = DocumentFile.fromTreeUri(context, treeUri) ?: return null
        val folderName = docDir.name ?: "Pasta"
        val tracks = scanAudioFiles(docDir, folderName)
        if (tracks.isEmpty()) return null

        val folder = RotationFolder(
            id = "${System.currentTimeMillis()}_${sequence.size}",
            name = folderName,
            treeUri = treeUri,
            allTracks = tracks.toMutableList()
        )
        refillAndShuffle(folder)
        sequence.add(folder)
        return folder
    }

    fun removeFolderAt(index: Int) {
        if (index in sequence.indices) {
            sequence.removeAt(index)
            if (currentStepIndex >= sequence.size) {
                currentStepIndex = 0
            }
        }
    }

    fun moveFolder(fromIndex: Int, toIndex: Int) {
        if (fromIndex in sequence.indices && toIndex in sequence.indices) {
            val item = sequence.removeAt(fromIndex)
            sequence.add(toIndex, item)
        }
    }

    /**
     * Pega a próxima faixa da pasta atual sem repetir e avança o ponteiro para a próxima pasta.
     */
    fun nextTrack(): AudioTrack? {
        if (sequence.isEmpty()) return null

        if (currentStepIndex >= sequence.size) {
            currentStepIndex = 0
        }

        val currentFolder = sequence[currentStepIndex]
        if (currentFolder.unplayedQueue.isEmpty()) {
            refillAndShuffle(currentFolder)
        }

        val chosen = currentFolder.unplayedQueue.removeAt(0)
        currentFolder.lastPlayedUri = chosen.uri

        // Avança para a próxima pasta da sequência (e volta para a primeira ao terminar)
        currentStepIndex = (currentStepIndex + 1) % sequence.size
        return chosen
    }

    fun peekNextTrack(): AudioTrack? {
        if (sequence.isEmpty()) return null
        val idx = currentStepIndex % sequence.size
        val folder = sequence[idx]
        if (folder.unplayedQueue.isEmpty()) {
            refillAndShuffle(folder)
        }
        return folder.unplayedQueue.firstOrNull()
    }

    private fun refillAndShuffle(folder: RotationFolder) {
        val shuffled = folder.allTracks.shuffled().toMutableList()
        // Evita que a primeira música do novo ciclo seja igual à última que acabou de tocar
        if (shuffled.size > 1 && shuffled.first().uri == folder.lastPlayedUri) {
            val first = shuffled.removeAt(0)
            shuffled.add(first)
        }
        folder.unplayedQueue.clear()
        folder.unplayedQueue.addAll(shuffled)
    }

    private fun scanAudioFiles(dir: DocumentFile, folderName: String): List<AudioTrack> {
        val validExtensions = setOf("mp3", "m4a", "aac", "wav", "ogg", "flac")
        return dir.listFiles()
            .filter { file ->
                file.isFile && (file.name?.substringAfterLast('.', "")?.lowercase() in validExtensions)
            }
            .map { file ->
                AudioTrack(
                    uri = file.uri,
                    name = file.name?.substringBeforeLast('.') ?: "Áudio sem nome",
                    folderName = folderName
                )
            }
    }
}
