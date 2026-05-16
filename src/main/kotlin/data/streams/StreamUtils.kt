package data.streams

import org.slf4j.LoggerFactory

/**
 * A utility object containing helper functions for processing and merging stream metadata.
 */
object StreamUtils {
    private val logger = LoggerFactory.getLogger(StreamUtils::class.java)

    /**
     * Merges a property value from a list of stream data objects.
     * It selects the first non-null/non-blank value encountered.
     * Logs a warning if different sources provide conflicting non-null values for the property.
     *
     * @param T The type of the stream data object (e.g., VideoStream, AudioStream).
     * @param propertyName The name of the property being merged (for logging).
     * @param streams The list of stream instances (e.g., from different parsers).
     * @param valueAccessor A function to get the specific property's value from a stream instance.
     * @return The first non-null value found, or null.
     */
    fun <T> mergeProperty(
        propertyName: String,
        streams: List<T>,
        valueAccessor: (T) -> String?,
    ): String? {
        var firstFoundValue: String? = null
        val allFoundValues = mutableSetOf<String>()

        for (stream in streams) {
            val candidate = valueAccessor(stream)
            if (candidate != null && candidate.isNotBlank()) {
                allFoundValues.add(candidate)

                if (firstFoundValue == null) {
                    firstFoundValue = candidate
                }
            }
        }

        if (allFoundValues.size > 1) {
            logger.warn(
                "Difference found for property '$propertyName'. Values found: ${
                    allFoundValues.joinToString("', '", "'", "'")
                }. Selected value (first found): '$firstFoundValue'."
            )
        }

        return firstFoundValue
    }
}
