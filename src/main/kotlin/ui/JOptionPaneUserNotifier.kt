package ui

import javax.swing.JOptionPane

class JOptionPaneUserNotifier : UserNotifier {
    override fun showError(message: String) {
        JOptionPane.showMessageDialog(null, message, "Erro", JOptionPane.ERROR_MESSAGE)
    }

    override fun showWarning(message: String) {
        JOptionPane.showMessageDialog(null, message, "Atenção", JOptionPane.WARNING_MESSAGE)
    }

    override fun showInfo(message: String) {
        JOptionPane.showMessageDialog(null, message, "Informação", JOptionPane.INFORMATION_MESSAGE)
    }

    override fun again(): Boolean {
        val option = JOptionPane.showConfirmDialog(null, "Deseja converter/cortar mais algum vídeo?")
        return option == 1
    }
}
