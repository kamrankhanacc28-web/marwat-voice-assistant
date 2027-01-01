package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.domain.QuickAppTarget
import com.example.domain.SimOption
import java.net.URLEncoder

sealed interface ActionResult {
    data object Success : ActionResult
    data class Info(val messageUrdu: String, val messageEnglish: String) : ActionResult
    data class Failure(val messageUrdu: String, val messageEnglish: String) : ActionResult
}

object PhoneActionsHelper {

    @SuppressLint("MissingPermission")
    fun getSimOptions(context: Context): List<SimOption> {
        val options = mutableListOf<SimOption>()
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPhoneState) {
            try {
                val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                val accounts = telecom?.callCapablePhoneAccounts.orEmpty()
                val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
                val activeSubs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
                    subManager?.activeSubscriptionInfoList.orEmpty()
                } else {
                    emptyList()
                }

                if (activeSubs.isNotEmpty()) {
                    activeSubs.sortedBy { it.simSlotIndex }.forEachIndexed { idx, sub ->
                        val slot = sub.simSlotIndex
                        val carrier = sub.carrierName?.toString()?.takeIf { it.isNotBlank() }
                            ?: sub.displayName?.toString()?.takeIf { it.isNotBlank() }
                            ?: "SIM ${slot + 1}"
                        val handle = accounts.getOrNull(idx) ?: accounts.firstOrNull {
                            it.id.contains(sub.subscriptionId.toString())
                        }
                        options.add(
                            SimOption(
                                slotIndex = slot,
                                displayName = "SIM ${slot + 1}",
                                carrierName = carrier,
                                accountHandle = handle
                            )
                        )
                    }
                } else if (accounts.isNotEmpty()) {
                    accounts.take(2).forEachIndexed { idx, handle ->
                        val label = telecom?.getPhoneAccount(handle)?.label?.toString()?.takeIf { it.isNotBlank() }
                            ?: "SIM ${idx + 1}"
                        options.add(
                            SimOption(
                                slotIndex = idx,
                                displayName = "SIM ${idx + 1}",
                                carrierName = label,
                                accountHandle = handle
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Fallback below
            }
        }

        if (options.isEmpty()) {
            options.add(SimOption(slotIndex = 0, displayName = "SIM 1", carrierName = "Default SIM", accountHandle = null))
            options.add(SimOption(slotIndex = 1, displayName = "SIM 2", carrierName = "Secondary SIM", accountHandle = null))
        }
        return options
    }

    @SuppressLint("MissingPermission")
    fun placeCall(
        context: Context,
        phoneNumber: String,
        simOption: SimOption?
    ): ActionResult {
        val cleanNumber = phoneNumber.filter { it.isDigit() || it == '+' }
        if (cleanNumber.isEmpty()) {
            return ActionResult.Failure(
                messageUrdu = "Phone number sahih nahi hai.",
                messageEnglish = "The phone number is invalid."
            )
        }

        val hasCallPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val uri = Uri.fromParts("tel", cleanNumber, null)
        return try {
            if (hasCallPermission) {
                val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                if (simOption?.accountHandle != null && telecom != null) {
                    val extras = android.os.Bundle().apply {
                        putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simOption.accountHandle)
                        putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, false)
                    }
                    telecom.placeCall(uri, extras)
                    return ActionResult.Success
                }

                val callIntent = Intent(Intent.ACTION_CALL, uri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    if (simOption?.accountHandle != null) {
                        putExtra(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, simOption.accountHandle)
                    }
                }
                context.startActivity(callIntent)
                ActionResult.Success
            } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(dialIntent)
                ActionResult.Info(
                    messageUrdu = "Call ijazat nahi mili, dialer khol diya hai.",
                    messageEnglish = "Call permission not granted, opened dialer instead."
                )
            }
        } catch (_: SecurityException) {
            val dialIntent = Intent(Intent.ACTION_DIAL, uri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            return try {
                context.startActivity(dialIntent)
                ActionResult.Info(
                    messageUrdu = "Dialer khol diya hai. Wahan se call button dabayein.",
                    messageEnglish = "Opened the dialer. Tap call to proceed."
                )
            } catch (_: Exception) {
                ActionResult.Failure(
                    messageUrdu = "Call shuru nahi ho saki.",
                    messageEnglish = "Unable to start the call."
                )
            }
        } catch (_: Exception) {
            ActionResult.Failure(
                messageUrdu = "Is phone par call app nahi mili.",
                messageEnglish = "No calling app found on this device."
            )
        }
    }

    fun openWhatsAppMessage(
        context: Context,
        phoneNumber: String,
        message: String
    ): ActionResult {
        val waNumber = ContactsHelper.normalizeForWhatsApp(phoneNumber)
        val encodedText = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$waNumber&text=$encodedText")
        val pm = context.packageManager

        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        val installedPkg = candidates.firstOrNull { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }

        if (installedPkg != null) {
            return try {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(installedPkg)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                ActionResult.Success
            } catch (_: Exception) {
                ActionResult.Failure(
                    messageUrdu = "WhatsApp open nahi ho saka.",
                    messageEnglish = "Could not open WhatsApp."
                )
            }
        }

        // Graceful fallback to browser link if WhatsApp package isn't detected
        return try {
            val webIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            if (webIntent.resolveActivity(pm) != null) {
                context.startActivity(webIntent)
                ActionResult.Info(
                    messageUrdu = "WhatsApp install nahi mila, link khol diya hai.",
                    messageEnglish = "WhatsApp app not found, opened WhatsApp link instead."
                )
            } else {
                ActionResult.Failure(
                    messageUrdu = "Is phone mein WhatsApp install nahi hai.",
                    messageEnglish = "WhatsApp is not installed on this device."
                )
            }
        } catch (_: Exception) {
            ActionResult.Failure(
                messageUrdu = "Is phone mein WhatsApp install nahi hai.",
                messageEnglish = "WhatsApp is not installed on this device."
            )
        }
    }

    /**
     * Creator Program-compliant zero-permission SMS launcher.
     * Opens the user's messaging app with recipient and message prefilled.
     */
    fun openSmsComposer(
        context: Context,
        phoneNumber: String,
        message: String
    ): ActionResult {
        val cleanNumber = phoneNumber.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanNumber")).apply {
            putExtra("sms_body", message)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(intent)
            ActionResult.Success
        } catch (_: Exception) {
            ActionResult.Failure(
                messageUrdu = "Is phone mein SMS app nahi mili.",
                messageEnglish = "No SMS app found on this device."
            )
        }
    }

    fun setAlarm(
        context: Context,
        hour24: Int,
        minute: Int,
        label: String
    ): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour24.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Marwat Alarm" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return try {
            context.startActivity(intent)
            ActionResult.Success
        } catch (_: Exception) {
            ActionResult.Failure(
                messageUrdu = "Alarm app nahi mili. Reminder list mein mehfooz kar diya hai.",
                messageEnglish = "No clock app found. Saved inside your reminders list."
            )
        }
    }

    fun findTorchCameraId(context: Context): String? {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return null
        return try {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }

    fun setTorch(context: Context, enabled: Boolean): ActionResult {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return ActionResult.Failure(
                messageUrdu = "Flashlight support mojood nahi hai.",
                messageEnglish = "Flashlight is not available on this device."
            )
        val cameraId = findTorchCameraId(context)
            ?: return ActionResult.Failure(
                messageUrdu = "Is phone par torch mojood nahi hai.",
                messageEnglish = "No torch hardware found on this device."
            )
        return try {
            cameraManager.setTorchMode(cameraId, enabled)
            ActionResult.Success
        } catch (_: Exception) {
            ActionResult.Failure(
                messageUrdu = "Torch change nahi ho saki. Shayad camera chal raha hai.",
                messageEnglish = "Could not toggle torch. Camera may be in use."
            )
        }
    }

    fun isAppInstalled(context: Context, target: QuickAppTarget): Boolean {
        val pm = context.packageManager
        if (target.packages.isNotEmpty()) {
            val foundPkg = target.packages.any { pkg ->
                pm.getLaunchIntentForPackage(pkg) != null
            }
            if (foundPkg) return true
        }
        val fallbackIntent = buildFallbackIntent(target) ?: return false
        return fallbackIntent.resolveActivity(pm) != null
    }

    fun openApp(context: Context, target: QuickAppTarget): ActionResult {
        val pm = context.packageManager
        for (pkg in target.packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return try {
                    context.startActivity(launchIntent)
                    ActionResult.Success
                } catch (_: Exception) {
                    continue
                }
            }
        }

        val fallback = buildFallbackIntent(target)
        if (fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return try {
                context.startActivity(fallback)
                ActionResult.Success
            } catch (_: Exception) {
                ActionResult.Failure(
                    messageUrdu = "${target.labelUrdu} is phone mein nahi mila.",
                    messageEnglish = "${target.labelEnglish} is not installed on this device."
                )
            }
        }

        return ActionResult.Failure(
            messageUrdu = "${target.labelUrdu} is phone mein install nahi hai.",
            messageEnglish = "${target.labelEnglish} is not installed on this device."
        )
    }

    private fun buildFallbackIntent(target: QuickAppTarget): Intent? = when (target) {
        QuickAppTarget.CAMERA -> Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        QuickAppTarget.GALLERY -> Intent(Intent.ACTION_VIEW).apply { type = "image/*" }
        QuickAppTarget.DIALER -> Intent(Intent.ACTION_DIAL)
        QuickAppTarget.SETTINGS -> Intent(Settings.ACTION_SETTINGS)
        QuickAppTarget.CLOCK -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
        QuickAppTarget.MAPS -> Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
        QuickAppTarget.CHROME -> Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
        QuickAppTarget.YOUTUBE -> Intent(Intent.ACTION_VIEW, Uri.parse("https://m.youtube.com"))
        else -> null
    }

    fun openAppSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Safe ignore
        }
    }
}
