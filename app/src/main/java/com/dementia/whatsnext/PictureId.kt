package com.dementia.whatsnext

/**
 * Identifies a picture on the patient screen.
 *
 * Bundled pictures use their [ButtonImageCatalog] id (`calendar`). A caregiver
 * photo uses `custom:<file name>`, where the file lives in the app's private
 * pictures directory. The file name is validated here because the id can come
 * from SharedPreferences or the appointment JSON, which adb can edit: a
 * well-formed id must never be able to point outside that directory.
 */
object PictureId {

    const val CUSTOM_PREFIX = "custom:"

    /** UUID webp names, e.g. `8f14e45f-ceea-467f-a8f5-6a4b3c2d1e00.webp`. */
    private val FILE_NAME = Regex("[a-z0-9]+(?:-[a-z0-9]+)*\\.webp")
    private const val MAX_FILE_NAME_CHARS = 64

    fun custom(fileName: String): String = CUSTOM_PREFIX + fileName

    /** The stored file name, or `null` when [id] is not a well-formed custom id. */
    fun customFileName(id: String?): String? {
        val value = id ?: return null
        if (!value.startsWith(CUSTOM_PREFIX)) return null
        val name = value.removePrefix(CUSTOM_PREFIX)
        if (name.length > MAX_FILE_NAME_CHARS) return null
        return name.takeIf { FILE_NAME.matches(it) }
    }

    /**
     * A bundled catalog id or a well-formed custom id; `null` for anything
     * else. Whether the file actually exists is a file-system question and
     * belongs to [PictureResolver], not to this pure unit.
     */
    fun displayableOrNull(id: String?): String? {
        val value = id ?: return null
        if (customFileName(value) != null) return value
        return ButtonImageCatalog.choiceFor(value)?.id
    }
}
