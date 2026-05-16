package ui

import com.formdev.flatlaf.FlatDarkLaf
import java.awt.Color
import javax.swing.UIManager

/**
 * Utility object for configuring the application's Look and Feel.
 *
 * It applies a customized "Amoled Dark" theme built on top of [FlatDarkLaf],
 * configuring specific UI Manager defaults for colors, backgrounds, and borders
 * to achieve a consistent, dark aesthetic across all Swing components.
 */
object ThemeConfig {
    // Amoled Theme Colors
    private val amoledBlack = Color(0, 0, 0)
    private val white = Color(255, 255, 255)
    private val darkGray = Color(30, 30, 30)
    private val buttonGray = Color(50, 50, 50) // Slightly lighter for buttons

    fun setup() {
        try {
            // Use FlatLaf Dark as the base
            FlatDarkLaf.setup()

            // Apply to UIManager
            val defaults = UIManager.getDefaults()

            // Global Backgrounds - Amoled Black
            defaults["Panel.background"] = amoledBlack
            defaults["Window.background"] = amoledBlack
            defaults["Dialog.background"] = amoledBlack
            defaults["OptionPane.background"] = amoledBlack
            defaults["Viewport.background"] = amoledBlack

            // Global Foregrounds - White
            defaults["Label.foreground"] = white
            defaults["Panel.foreground"] = white
            defaults["OptionPane.foreground"] = white
            defaults["OptionPane.messageForeground"] = white

            // Buttons - Gray Background, White Text
            defaults["Button.background"] = buttonGray
            defaults["Button.foreground"] = white
            defaults["Button.borderColor"] = darkGray
            defaults["Button.hoverBorderColor"] = white
            defaults["Button.focusedBorderColor"] = white

            // Inputs - Dark Gray Background, White Text
            defaults["TextField.background"] = darkGray
            defaults["TextField.foreground"] = white
            defaults["TextField.caretForeground"] = white

            defaults["TextArea.background"] = darkGray
            defaults["TextArea.foreground"] = white
            defaults["TextArea.caretForeground"] = white

            defaults["List.background"] = darkGray
            defaults["List.foreground"] = white

            defaults["ComboBox.background"] = darkGray
            defaults["ComboBox.foreground"] = white
            defaults["ComboBox.buttonBackground"] = buttonGray

            defaults["CheckBox.background"] = amoledBlack
            defaults["CheckBox.foreground"] = white

            defaults["RadioButton.background"] = amoledBlack
            defaults["RadioButton.foreground"] = white

            defaults["ProgressBar.background"] = darkGray
            defaults["ProgressBar.foreground"] = white
            defaults["ProgressBar.selectionForeground"] = amoledBlack
            defaults["ProgressBar.selectionBackground"] = white

            // Title Bar (FlatLaf specific)
            defaults["TitlePane.background"] = amoledBlack
            defaults["TitlePane.foreground"] = white
            defaults["TitlePane.inactiveBackground"] = amoledBlack
            defaults["TitlePane.inactiveForeground"] = Color.GRAY

            // Remove rounding for a sharper look (optional, but fits 'Amoled' vibe)
            defaults["Button.arc"] = 0
            defaults["Component.arc"] = 0
            defaults["ProgressBar.arc"] = 0
            defaults["TextComponent.arc"] = 0
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
