package com.dementia.whatsnext

/**
 * The entries one picture picker offers and the entry it starts on.
 *
 * Pure so the two pickers cannot drift: the default picture offers the bundled
 * pictures plus the caregiver's own photo (which is never a bundled id), and an
 * appointment additionally offers "standard" and one extra entry for an id that
 * is not bundled (a caregiver photo or older data). A bundled choice must never
 * appear twice.
 *
 * [selectedIndex] is resolved from the preferred id and falls back to the first
 * entry, so a hand-edited or missing id still opens the picker on something.
 */
class PictureChoices(
    val ids: List<String?>,
    val labels: List<String>,
    val selectedIndex: Int
) {

    fun idAt(position: Int): String? = ids.getOrNull(position)

    companion object {

        /**
         * Default-picture entries. [storedId] is the saved default, [customId]
         * the caregiver's own photo if the saved default resolves to one.
         */
        fun forDefault(
            bundled: List<String>,
            customId: String?,
            storedId: String?,
            labelFor: (String) -> String
        ): PictureChoices {
            val ids = bundled + listOfNotNull(customId)
            val labels = bundled.map(labelFor) + listOfNotNull(customId?.let(labelFor))
            val preferred = customId ?: storedId
            return PictureChoices(
                ids = ids,
                labels = labels,
                selectedIndex = ids.indexOf(preferred).coerceAtLeast(0)
            )
        }

        /**
         * Appointment entries: "standard" first, then the bundled pictures, then
         * one extra entry for [imageId] when it is not bundled.
         */
        fun forAppointment(
            bundled: List<String>,
            imageId: String?,
            noneLabel: String,
            labelFor: (String) -> String
        ): PictureChoices {
            val extra = imageId?.takeIf { it !in bundled }
            val ids = listOf<String?>(null) + bundled + listOfNotNull(extra)
            val labels = listOf(noneLabel) +
                bundled.map(labelFor) +
                listOfNotNull(extra?.let(labelFor))
            return PictureChoices(
                ids = ids,
                labels = labels,
                selectedIndex = ids.indexOf(imageId).coerceAtLeast(0)
            )
        }
    }
}
