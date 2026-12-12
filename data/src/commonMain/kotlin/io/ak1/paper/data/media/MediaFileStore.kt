package io.ak1.paper.data.media

/**
 * Reads and writes the local files behind media uris. Uris never sync; this
 * is the seam the blob queue uses to turn server bytes into a local file
 * (download) and a local file into bytes (upload). Platform implementations
 * are bound in each platformDataModule.
 */
interface MediaFileStore {

    /** Bytes behind [uri], or null when the file is gone/unreadable. */
    suspend fun read(uri: String): ByteArray?

    /**
     * Persist [bytes] as this device's file for [mediaId]; returns the uri to
     * store on the row (loadable by coil on this platform).
     */
    suspend fun write(mediaId: String, bytes: ByteArray): String
}
