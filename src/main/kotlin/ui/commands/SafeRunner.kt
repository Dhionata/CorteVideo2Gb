package ui.commands

import ui.OperationCancelledException
import ui.userNotifier.UserNotifier

/**
 * Singleton contendo funções utilitárias para execução segura de operações de UI.
 */
object SafeRunner {
    /**
     * Função utilitária inline para unificar e centralizar o tratamento de erros e exceções
     * comuns de interface gráfica de usuário (DRY).
     */
    inline fun runSafe(
        logger: org.slf4j.Logger,
        userNotifier: UserNotifier,
        errorMessage: String,
        action: () -> Unit,
    ) {
        try {
            action()
        } catch (e: OperationCancelledException) {
            throw e
        } catch (e: Exception) {
            logger.error(errorMessage, e)
            userNotifier.showError("$errorMessage\n${e.message}")
        }
    }
}
