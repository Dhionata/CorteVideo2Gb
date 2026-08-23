package ui.fileSelector

/**
 * Defines a contract for prompting the user to choose whether they want to
 * select individual files or whole directories.
 */
interface SelectionSourcePrompt {

    /**
     * Displays a prompt allowing the user to choose between selecting files or directories.
     *
     * @return [SelectionSourceType.FILES] or [SelectionSourceType.DIRECTORIES].
     * @throws ui.OperationCancelledException If the user cancels the prompt.
     */
    fun promptSelectionSource(): SelectionSourceType
}
