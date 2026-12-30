@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.kevin.icc.ui.auth

import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitView
import com.kevin.icc.ui.theme.IccColors
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCAction
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventEditingChanged
import platform.UIKit.UIFont
import platform.UIKit.UIKeyboardTypeDefault
import platform.UIKit.UIKeyboardTypeEmailAddress
import platform.UIKit.UIReturnKeyType
import platform.UIKit.UITextAutocapitalizationType
import platform.UIKit.UITextAutocorrectionType
import platform.UIKit.UITextContentTypePassword
import platform.UIKit.UITextContentTypeUsername
import platform.UIKit.UITextField
import platform.UIKit.UITextFieldDelegateProtocol
import platform.darwin.NSObject

private class FieldController(private val chain: CredentialChain) : NSObject(), UITextFieldDelegateProtocol {
    var onValueChange: (String) -> Unit = {}
    var kind: CredentialKind = CredentialKind.Username

    @ObjCAction
    fun textChanged(field: UITextField) {
        onValueChange(field.text.orEmpty())
    }

    override fun textFieldShouldReturn(textField: UITextField): Boolean {
        if (kind == CredentialKind.Username) chain.focusPassword() else textField.resignFirstResponder()
        return true
    }
}

@Composable
actual fun CredentialInput(
    value: String,
    onValueChange: (String) -> Unit,
    kind: CredentialKind,
    passwordVisible: Boolean,
    chain: CredentialChain,
    modifier: Modifier
) {
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    // UIKit holds the target and the delegate weakly: remember keeps the controller alive.
    val controller = remember { FieldController(chain) }
    controller.kind = kind
    controller.onValueChange = { currentOnValueChange(it) }
    val textColor = MaterialTheme.colorScheme.onSurface.toUIColor()

    UIKitView(
        factory = {
            UITextField().apply {
                val password = kind == CredentialKind.Password
                textContentType = if (password) UITextContentTypePassword else UITextContentTypeUsername
                keyboardType = if (password) UIKeyboardTypeDefault else UIKeyboardTypeEmailAddress
                returnKeyType = if (password) UIReturnKeyType.UIReturnKeyDone else UIReturnKeyType.UIReturnKeyNext
                autocapitalizationType = UITextAutocapitalizationType.UITextAutocapitalizationTypeNone
                autocorrectionType = UITextAutocorrectionType.UITextAutocorrectionTypeNo
                font = UIFont.systemFontOfSize(17.0)
                tintColor = IccColors.Blue.toUIColor()
                delegate = controller
                addTarget(controller, NSSelectorFromString("textChanged:"), UIControlEventEditingChanged)
                if (password) chain.focusPassword = { becomeFirstResponder() }
            }
        },
        update = { field ->
            if (field.text.orEmpty() != value) field.text = value
            field.secureTextEntry = kind == CredentialKind.Password && !passwordVisible
            field.textColor = textColor
        },
        modifier = modifier.height(24.dp)
    )
}

private fun Color.toUIColor(): UIColor =
    UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
