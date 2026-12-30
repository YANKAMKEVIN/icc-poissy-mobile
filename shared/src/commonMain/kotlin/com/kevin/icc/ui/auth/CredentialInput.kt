package com.kevin.icc.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

enum class CredentialKind { Username, Password }

/** Links the two login fields so the keyboard's "next" key moves to the password. */
class CredentialChain {
    var focusPassword: () -> Unit = {}
}

/**
 * The text input of the iOS login card. On iPhone it is a real UIKit field: Compose text fields are not
 * seen by Password AutoFill, so the saved passwords were never offered.
 */
@Composable
expect fun CredentialInput(
    value: String,
    onValueChange: (String) -> Unit,
    kind: CredentialKind,
    passwordVisible: Boolean,
    chain: CredentialChain,
    modifier: Modifier
)
