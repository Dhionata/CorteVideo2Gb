package data

import java.util.Locale
import java.util.ResourceBundle

class Message(val messages: ResourceBundle = ResourceBundle.getBundle("messages", Locale.getDefault()))
