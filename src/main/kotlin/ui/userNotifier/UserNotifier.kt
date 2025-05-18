package ui.userNotifier

import audio.adjust.AudioAdjustmentData
import data.streams.audio.AudioStream
import java.io.File

/**
 * Defines a contract for components responsible for interacting with the user,
 * primarily for displaying messages (errors, warnings, info) and obtaining
 * user input or confirmation through various dialogs.
 *
 * Implementations typically wrap a specific UI framework (like Swing's JOptionPane
 * or JDialog as seen in [JOptionPaneUserNotifier]) to present these interactions.
 * Many methods in implementations like [JOptionPaneUserNotifier] may terminate
 * the application (`exitProcess(0)`) if the user cancels an operation (e.g.,
 * closes a dialog window). Implementations are also expected to handle logging
 * of user choices and displayed messages.
 *
 * @see JOptionPaneUserNotifier An example implementation using Swing's JOptionPane and JDialog.
 */
interface UserNotifier {

    /**
     * Displays a critical error message to the user.
     * Implementations typically use a modal error dialog.
     * The error should also be logged appropriately (e.g., SEVERE level).
     *
     * @param message The error message content to display.
     * @see JOptionPaneUserNotifier.showError
     */
    fun showError(message: String)

    /**
     * Displays a non-critical warning message to the user.
     * Implementations typically use a modal warning dialog.
     * The warning should also be logged (e.g., WARNING level).
     *
     * @param message The warning message content to display.
     * @see JOptionPaneUserNotifier.showWarning
     */
    fun showWarning(message: String)

    /**
     * Displays an informational message to the user.
     * Implementations typically use a modal information dialog.
     * The message should also be logged (e.g., INFO level).
     *
     * @param message The informational message content to display.
     * @see JOptionPaneUserNotifier.showInfo
     */
    fun showInfo(message: String)

    /**
     * Asks the user if they want to perform the primary application task again.
     * Implementations typically use a confirmation dialog (e.g., Yes/No).
     * User choice should be logged.
     *
     * @return `true` if the user chooses to run again (e.g., clicks "Yes"),
     *         `false` otherwise.
     * @see JOptionPaneUserNotifier.again
     */
    fun again(): Boolean

    /**
     * Presents the user with a predefined list of main application operations
     * (e.g., split, merge, join, re-encode) and asks them to choose one.
     * Implementations typically use a selection dialog with buttons or a list.
     * User choice should be logged. Cancellation might terminate the application.
     *
     * @return An integer identifier (often the index) corresponding to the
     *         user's selected operation.
     * @see JOptionPaneUserNotifier.option
     */
    fun option(): Int

    /**
     * Allows the user to select specific audio streams from potentially two
     * different input files (`file1`, `file2`).
     * Implementations typically present checkboxes for each available stream
     * in a dialog, possibly in multiple steps if two files are involved.
     * User selections should be logged. Cancellation might terminate the application.
     *
     * @param audioStreams1 A list of [AudioStream] objects available in `file1`.
     * @param audioStreams2 A list of [AudioStream] objects available in `file2`.
     *                    *(Note: Parameter name might ideally be `audioStream2`)*.
     * @param file1 The first source [File].
     * @param file2 The second source [File].
     * @return A list of pairs, where each pair contains the source [File] and
     *         the selected [AudioStream] from that file.
     * @see JOptionPaneUserNotifier.selectAudioStreams
     * @see AudioStream
     */
    fun selectAudioStreams(
        audioStreams1: List<AudioStream>,
        audioStreams2: List<AudioStream>,
        file1: File,
        file2: File,
    ): List<Pair<File, AudioStream>>

    /**
     * Informs the user that a selected file might be too small or invalid
     * and asks for the next course of action (e.g., select another file, exit).
     * Implementations typically use a selection dialog.
     * User choice should be logged. Cancellation might terminate the application.
     *
     * @return An integer identifier representing the user's chosen action.
     * @see JOptionPaneUserNotifier.smallFile
     */
    fun smallFile(): Int

    /**
     * Informs the user about insufficient disk space for the requested operation.
     * Implementations typically use a warning dialog.
     * The notification should be logged.
     *
     * @see JOptionPaneUserNotifier.noFreeSpace
     */
    fun noFreeSpace()

    /**
     * Prompts the user to select a codec from a provided list of available codecs.
     * Implementations typically use a dropdown or list selection dialog.
     * User selection should be logged. Cancellation might terminate the application.
     *
     * @param availableCodecs An array of strings representing the names of
     *                        available codecs to choose from.
     * @return The name of the codec selected by the user.
     * @see JOptionPaneUserNotifier.codecSelection
     */
    fun codecSelection(availableCodecs: Array<String>): String

    /**
     * Allows the user to select one or more audio streams and specify an
     * adjustment value (e.g., time offset) and direction (advance/delay).
     * Implementations typically use a dialog with checkboxes, an input field,
     * and radio buttons. Input validation is expected.
     * User selections and parameters should be logged. Cancellation might terminate the application.
     *
     * @param audioStreams The list of [AudioStream] objects from which the user
     *                     can select streams to adjust.
     * @return An [AudioAdjustmentData] object containing the list of selected streams,
     *         the adjustment value, and whether it's an advance or delay.
     * @throws IllegalArgumentException if `audioStreams` is empty.
     * @see JOptionPaneUserNotifier.adjustAudioStreams
     * @see AudioAdjustmentData
     * @see AudioStream
     */
    fun adjustAudioStreams(
        audioStreams: List<AudioStream>,
    ): AudioAdjustmentData

    /**
     * Displays a specific message and asks the user for a simple Yes/No confirmation.
     * Implementations typically use a confirmation dialog.
     * User choice should be logged. Cancellation might terminate the application.
     *
     * @param message The question or statement requiring confirmation.
     * @return `true` if the user confirms (e.g., clicks "Yes"), `false` otherwise.
     * @see JOptionPaneUserNotifier.confirmation
     */
    fun confirmation(message: String): Boolean

    /**
     * Prompts the user to enter a desired target size for an output file,
     * often used in operations like re-encoding or splitting.
     * Implementations typically use an input dialog and should validate the input.
     * Entering blank input might signify using a default value (returning null).
     * User input should be logged. Cancellation might terminate the application.
     *
     * @return The desired size as a [Double] (e.g., percentage, size in MB),
     *         or `null` if the user indicates they want to use a default/skip this.
     * @see JOptionPaneUserNotifier.expectedSize
     */
    fun expectedSize(): Double?

    /**
     * Prompts the user to specify a desired file extension, showing the original
     * extension for context.
     * Implementations typically use an input dialog.
     * User input should be logged. Cancellation might terminate the application.
     *
     * @param original The original file extension (without the dot) for context.
     * @return The file extension string entered by the user (without the dot).
     * @see JOptionPaneUserNotifier.whichExtension
     */
    fun whichExtension(original: String): String

    /**
     * Prompts the user to select a comparison method from a provided list,
     * often used for video/audio quality assessment tasks.
     * Implementations typically use a dropdown or list selection dialog.
     * User selection should be logged. Cancellation might terminate the application.
     *
     * @param availableMethods An array of strings representing the names of
     *                         available comparison methods.
     * @return The name of the comparison method selected by the user.
     * @see JOptionPaneUserNotifier.selectComparisonMethod
     */
    fun selectComparisonMethod(availableMethods: Array<String>): String

    /**
     * When dealing with two input files, prompts the user to select which file
     * contains the primary video stream to be used in the output.
     * Implementations typically use a selection dialog showing the names of the two files.
     * User selection should be logged. Cancellation might terminate the application.
     *
     * @param file1 The first candidate [File].
     * @param file2 The second candidate [File].
     * @return The [File] object selected by the user as the source of the video stream.
     * @see JOptionPaneUserNotifier.selectVideoStream
     */
    fun selectVideoStream(file1: File, file2: File): File
}
