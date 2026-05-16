package data

import java.util.*

/**
 * Utility class for retrieving localized messages from resource bundles.
 *
 * @property messages The [ResourceBundle] containing the localized strings. Defaults to the "messages" bundle.
 */
class Message(val messages: ResourceBundle = ResourceBundle.getBundle("messages"))
