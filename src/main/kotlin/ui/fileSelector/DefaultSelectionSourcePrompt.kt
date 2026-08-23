package ui.fileSelector

import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import java.awt.Component
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.util.*
import javax.swing.*
import javax.swing.border.EmptyBorder

/**
 * Default implementation of [SelectionSourcePrompt] using a clean modal dialog
 * matching the FlatLaf theme.
 *
 * @property messages Resource bundle for localized messages.
 */
class DefaultSelectionSourcePrompt(
    private val messages: ResourceBundle,
) : SelectionSourcePrompt {

    companion object {
        private val logger = LoggerFactory.getLogger(DefaultSelectionSourcePrompt::class.java)
    }

    override fun promptSelectionSource(): SelectionSourceType {
        logger.info("Prompting user for selection mode (Files vs Directories).")

        val title = if (messages.containsKey("opcoes")) messages.getString("opcoes") else "Opções"
        val messageText = if (messages.containsKey("selecionar_modo_origem")) {
            messages.getString("selecionar_modo_origem")
        } else {
            "Como deseja selecionar os vídeos?"
        }
        val fileOptionText = if (messages.containsKey("selecionar_arquivos")) {
            messages.getString("selecionar_arquivos")
        } else {
            "Arquivo(s)"
        }
        val folderOptionText = if (messages.containsKey("selecionar_pastas")) {
            messages.getString("selecionar_pastas")
        } else {
            "Pasta(s)"
        }

        val ownerFrame = JFrame().apply {
            defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            setSize(0, 0)
            isUndecorated = true
            isVisible = true
        }

        var chosenType: SelectionSourceType? = null
        val dialog = JDialog(ownerFrame, title, true)

        val panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = EmptyBorder(15, 20, 15, 20)
        }

        val messageLabel = JLabel(messageText).apply {
            alignmentX = Component.CENTER_ALIGNMENT
        }
        panel.add(messageLabel)
        panel.add(Box.createVerticalStrut(15))

        val buttonsPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.X_AXIS)
            alignmentX = Component.CENTER_ALIGNMENT
        }

        val fileButton = JButton(fileOptionText).apply {
            addActionListener {
                chosenType = SelectionSourceType.FILES
                dialog.dispose()
            }
        }

        val folderButton = JButton(folderOptionText).apply {
            addActionListener {
                chosenType = SelectionSourceType.DIRECTORIES
                dialog.dispose()
            }
        }

        buttonsPanel.add(fileButton)
        buttonsPanel.add(Box.createHorizontalStrut(15))
        buttonsPanel.add(folderButton)
        panel.add(buttonsPanel)

        dialog.add(panel)
        dialog.pack()
        dialog.setLocationRelativeTo(null)

        dialog.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(e: WindowEvent?) {
                dialog.dispose()
            }
        })

        dialog.isVisible = true
        ownerFrame.dispose()

        val result = chosenType
        if (result != null) {
            logger.info("User selected source mode: {}", result)
            return result
        }

        logger.info("User cancelled source mode selection prompt.")
        throw OperationCancelledException("Selection mode prompt cancelled.")
    }
}
