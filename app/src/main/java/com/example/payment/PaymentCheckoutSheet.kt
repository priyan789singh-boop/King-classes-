package com.example.payment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Course
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentCheckoutSheet(
    course: Course,
    onDismiss: () -> Unit,
    onVerifyAndUnlock: suspend (course: Course, method: String, maskedInstrument: String) -> Result<String>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gateway = remember { KingPayGatewayClient() }

    var method by remember { mutableStateOf(GatewayPaymentMethod.UPI) }
    var upiId by remember { mutableStateOf("") }
    var cardDraft by remember { mutableStateOf(CardDraft()) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var upiAppStatus by remember { mutableStateOf<String?>(null) }
    var verifiedRef by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.payment_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                IconButton(onClick = { if (!isProcessing) onDismiss() }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
                }
            }

            // Order Summary Card
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.payment_course_summary),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(course.title, style = MaterialTheme.typography.titleMedium)
                        Text(course.mentorName, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "₹${course.priceInr}",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (verifiedRef != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = EmeraldSuccess.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = stringResource(R.string.payment_success_msg),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Ref: $verifiedRef",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth().testTag("payment_done_button")
                        ) {
                            Text(stringResource(R.string.action_open_course))
                        }
                    }
                }
            } else {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = method == GatewayPaymentMethod.UPI,
                        onClick = {
                            method = GatewayPaymentMethod.UPI
                            errorMsg = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("payment_tab_upi")
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("UPI")
                    }
                    SegmentedButton(
                        selected = method == GatewayPaymentMethod.CARD,
                        onClick = {
                            method = GatewayPaymentMethod.CARD
                            errorMsg = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("payment_tab_card")
                    ) {
                        Icon(Icons.Filled.CreditCard, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Card")
                    }
                }

                if (method == GatewayPaymentMethod.UPI) {
                    Text(
                        text = stringResource(R.string.payment_method_upi),
                        style = MaterialTheme.typography.labelLarge
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(UpiAppProvider.entries) { app ->
                            FilterChip(
                                selected = upiId.endsWith(app.handleSuffix),
                                onClick = {
                                    val prefix = upiId.substringBefore("@").ifBlank { "scholar" }
                                    upiId = "$prefix${app.handleSuffix}"
                                    errorMsg = null
                                },
                                label = { Text(app.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = {
                            upiId = it
                            errorMsg = null
                        },
                        label = { Text(stringResource(R.string.payment_upi_id_label)) },
                        placeholder = { Text(stringResource(R.string.payment_upi_id_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("upi_id_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val launched = gateway.tryLaunchUpiApp(context, course.title, course.priceInr)
                            upiAppStatus = if (launched) {
                                "Opened installed UPI app"
                            } else {
                                "No external UPI app installed on emulator — verify directly below"
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.payment_upi_launch_app))
                    }
                    if (upiAppStatus != null) {
                        Text(
                            text = upiAppStatus ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.payment_method_card),
                        style = MaterialTheme.typography.labelLarge
                    )
                    OutlinedTextField(
                        value = cardDraft.numberDigits,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(16)
                            cardDraft = cardDraft.copy(numberDigits = digits)
                            errorMsg = null
                        },
                        label = { Text(stringResource(R.string.payment_card_number)) },
                        supportingText = {
                            if (cardDraft.numberDigits.length >= 4) {
                                Text(PaymentValidator.detectCardNetwork(cardDraft.numberDigits))
                            }
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("card_number_input")
                    )
                    OutlinedTextField(
                        value = cardDraft.holderName,
                        onValueChange = {
                            cardDraft = cardDraft.copy(holderName = it)
                            errorMsg = null
                        },
                        label = { Text(stringResource(R.string.payment_card_holder)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = cardDraft.expiryMmYy,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(4)
                                val formatted = if (digits.length > 2) "${digits.take(2)}/${digits.drop(2)}" else digits
                                cardDraft = cardDraft.copy(expiryMmYy = formatted)
                                errorMsg = null
                            },
                            label = { Text(stringResource(R.string.payment_card_expiry)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cardDraft.cvv,
                            onValueChange = { raw ->
                                cardDraft = cardDraft.copy(cvv = raw.filter { it.isDigit() }.take(4))
                                errorMsg = null
                            },
                            label = { Text(stringResource(R.string.payment_card_cvv)) },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                HorizontalDivider()

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.payment_secure_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = {
                        errorMsg = null
                        isProcessing = true
                        scope.launch {
                            val verification = if (method == GatewayPaymentMethod.UPI) {
                                gateway.verifyUpiPayment(upiId, course.id, course.priceInr)
                            } else {
                                gateway.verifyCardPayment(cardDraft, course.id, course.priceInr)
                            }
                            when (verification) {
                                is PaymentVerificationResult.Failed -> {
                                    isProcessing = false
                                    errorMsg = verification.reason
                                }
                                is PaymentVerificationResult.Verified -> {
                                    // Clear sensitive in-memory CVV & PAN immediately
                                    cardDraft = CardDraft()
                                    val unlockRes = onVerifyAndUnlock(
                                        course,
                                        verification.method.name,
                                        verification.maskedInstrument
                                    )
                                    isProcessing = false
                                    unlockRes.onSuccess { txRef ->
                                        verifiedRef = "${verification.paymentId} • $txRef"
                                    }.onFailure { err ->
                                        errorMsg = err.localizedMessage ?: "Unlock failed"
                                    }
                                }
                            }
                        }
                    },
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("pay_now_button")
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.payment_processing))
                    } else {
                        Text(stringResource(R.string.payment_pay_now, course.priceInr))
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
