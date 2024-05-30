package ui

import java.util.logging.Logger
import javax.swing.JOptionPane

class JOptionPaneUserNotifier : UserNotifier {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun showError(message: String) {
        JOptionPane.showMessageDialog(null, message, "Erro", JOptionPane.ERROR_MESSAGE)
        logger.severe(message)
    }

    override fun showWarning(message: String) {
        JOptionPane.showMessageDialog(null, message, "Atenção", JOptionPane.WARNING_MESSAGE)
        logger.warning(message)
    }

    override fun showInfo(message: String) {
        JOptionPane.showMessageDialog(null, message, "Informação", JOptionPane.INFORMATION_MESSAGE)
        logger.info(message)
    }

    override fun again(): Boolean {
        val option = JOptionPane.showConfirmDialog(
            null,
            "Deseja converter/cortar mais algum vídeo?",
            "Executar novamente",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE,
        )
        return option == 0.also {
            logger.info("Opção: ${if (option == 0) "true" else if (option == 1) "false" else "X"}")
        }
    }
}
