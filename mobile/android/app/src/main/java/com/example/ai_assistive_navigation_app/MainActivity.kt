package com.example.ai_assistive_navigation_app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai_assistive_navigation_app.data.ConnectionStatus
import com.example.ai_assistive_navigation_app.ui.AppRoot
import com.example.ai_assistive_navigation_app.ui.theme.AssistiveTheme
import com.example.ai_assistive_navigation_app.ui.theme.MinTouchTarget
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.net.Inet6Address
import java.net.InetAddress
import com.example.ai_assistive_navigation_app.ui.viewmodel.AppViewModelProvider
import com.example.ai_assistive_navigation_app.ui.viewmodel.AssistViewModel
import com.example.ai_assistive_navigation_app.ui.viewmodel.HistoryViewModel
import com.example.ai_assistive_navigation_app.ui.viewmodel.SettingsViewModel
import com.example.ai_assistive_navigation_app.ui.viewmodel.SosViewModel

class MainActivity : ComponentActivity() {

    // Activity-scoped, so every route shares one instance of each.
    private val assistViewModel: AssistViewModel by viewModels { AppViewModelProvider.Factory }
    private val historyViewModel: HistoryViewModel by viewModels { AppViewModelProvider.Factory }
    private val sosViewModel: SosViewModel by viewModels { AppViewModelProvider.Factory }
    private val settingsViewModel: SettingsViewModel by viewModels { AppViewModelProvider.Factory }

    // An empty result means the request was cancelled (for example because another request was
    // already showing), not answered, so it must not be reported as a denial.
    private val assistPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.isNotEmpty()) {
                assistViewModel.onPermissionsResult(hasAll(ASSIST_PERMISSIONS))
            }
        }

    private val locationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.isNotEmpty()) {
                sosViewModel.onLocationPermissionResult(hasAny(LOCATION_PERMISSIONS))
            }
        }

    // Android 17 local network protection: an app targeting API 37 needs the runtime permission
    // ACCESS_LOCAL_NETWORK to connect to a server on the LAN, such as http://192.168.1.20:3000.
    private val localNetworkPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.isEmpty()) return@registerForActivityResult
            if (hasLocalNetworkAccess()) {
                onLocalNetworkAccessGranted()
            } else {
                localNetworkNotice = localNetworkAskedFor?.let { LocalNetworkNotice(it, denied = true) }
            }
        }

    /** The explanation shown before, or after denying, the local network permission request. */
    private var localNetworkNotice by mutableStateOf<LocalNetworkNotice?>(null)

    /** The backend address last offered local network access, so it is offered once per launch. */
    private var localNetworkAskedFor: String? = null

    /** The backend address needs local network access that is not granted yet. */
    private var localNetworkAccessMissing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState != null) {
            localNetworkAskedFor = savedInstanceState.getString(KEY_LOCAL_NETWORK_ASKED_FOR)
            localNetworkAccessMissing = savedInstanceState.getBoolean(KEY_LOCAL_NETWORK_MISSING)
            localNetworkNotice = savedInstanceState.getString(KEY_LOCAL_NETWORK_NOTICE_URL)?.let { url ->
                LocalNetworkNotice(url, savedInstanceState.getBoolean(KEY_LOCAL_NETWORK_NOTICE_DENIED))
            }
        }

        // Ask on launch, but not again when the activity is only being recreated.
        if (savedInstanceState == null && !hasAll(ASSIST_PERMISSIONS)) {
            requestAssistPermissions()
        }
        // A retained ViewModel already knows the backend status after a configuration change.
        if (settingsViewModel.uiState.value.connection == ConnectionStatus.UNKNOWN) {
            settingsViewModel.checkConnection()
        }

        setContent {
            AssistiveTheme {
                AppRoot(
                    assistViewModel = assistViewModel,
                    historyViewModel = historyViewModel,
                    sosViewModel = sosViewModel,
                    settingsViewModel = settingsViewModel,
                    onRequestAssistPermissions = { requestAssistPermissions() },
                    onRequestLocationPermission = { requestLocationPermission() },
                )

                // The saved address arrives after launch and changes when the user saves a new one.
                val settings by settingsViewModel.uiState.collectAsStateWithLifecycle()
                val backendUrl = settings.settings.backendUrl
                LaunchedEffect(backendUrl) { offerLocalNetworkAccess(backendUrl) }

                localNetworkNotice?.let { notice ->
                    LocalNetworkDialog(
                        notice = notice,
                        onContinue = {
                            localNetworkNotice = null
                            localNetworkPermissionLauncher.launch(arrayOf(LOCAL_NETWORK_PERMISSION))
                        },
                        onDismiss = { localNetworkNotice = null },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Revoking a permission kills the process, so a resume can only reveal a new grant,
        // typically one made in system Settings. Denials are reported by the launchers alone, so
        // an answer the user already gave is not reported again on every resume.
        if (!assistViewModel.uiState.value.permissionsGranted && hasAll(ASSIST_PERMISSIONS)) {
            assistViewModel.onPermissionsResult(true)
        }
        if (!sosViewModel.uiState.value.locationPermissionGranted && hasAny(LOCATION_PERMISSIONS)) {
            sosViewModel.onLocationPermissionResult(true)
        }
        if (localNetworkAccessMissing && hasLocalNetworkAccess()) {
            onLocalNetworkAccessGranted()
        }
    }

    override fun onStop() {
        super.onStop()
        // With TalkBack, hold-to-talk is a toggle, so leaving the app while listening would keep
        // the microphone recording in the background. A configuration change keeps it going.
        if (!isChangingConfigurations) assistViewModel.cancelListening()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_LOCAL_NETWORK_ASKED_FOR, localNetworkAskedFor)
        outState.putBoolean(KEY_LOCAL_NETWORK_MISSING, localNetworkAccessMissing)
        localNetworkNotice?.let { notice ->
            outState.putString(KEY_LOCAL_NETWORK_NOTICE_URL, notice.backendUrl)
            outState.putBoolean(KEY_LOCAL_NETWORK_NOTICE_DENIED, notice.denied)
        }
    }

    /**
     * Explains, then requests, local network access when the backend is a LAN address on Android
     * 17+. Loopback (localhost through adb reverse) and internet servers need no permission.
     */
    private fun offerLocalNetworkAccess(backendUrl: String) {
        if (!isLocalNetworkAddress(backendUrl) || hasLocalNetworkAccess()) return
        localNetworkAccessMissing = true
        if (backendUrl == localNetworkAskedFor) return
        localNetworkAskedFor = backendUrl
        localNetworkNotice = LocalNetworkNotice(backendUrl, denied = false)
    }

    /** The backend check that ran without the permission failed, so it is repeated now. */
    private fun onLocalNetworkAccessGranted() {
        localNetworkAccessMissing = false
        localNetworkNotice = null
        settingsViewModel.checkConnection()
    }

    /** True below Android 17, where the local network needs no permission. */
    private fun hasLocalNetworkAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN || isGranted(LOCAL_NETWORK_PERMISSION)

    private fun requestAssistPermissions() {
        assistPermissionLauncher.launch(ASSIST_PERMISSIONS)
    }

    private fun requestLocationPermission() {
        locationPermissionLauncher.launch(LOCATION_PERMISSIONS)
    }

    private fun hasAll(permissions: Array<String>): Boolean = permissions.all { isGranted(it) }

    private fun hasAny(permissions: Array<String>): Boolean = permissions.any { isGranted(it) }

    private fun isGranted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        val ASSIST_PERMISSIONS = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)

        // Either grant counts: an approximate fix is still worth sending with an SOS, and on
        // Android 12+ the user may allow only approximate location.
        val LOCATION_PERMISSIONS = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

        // A runtime permission since API 37; only checked or requested there.
        const val LOCAL_NETWORK_PERMISSION = Manifest.permission.ACCESS_LOCAL_NETWORK

        const val KEY_LOCAL_NETWORK_ASKED_FOR = "localNetworkAskedFor"
        const val KEY_LOCAL_NETWORK_MISSING = "localNetworkMissing"
        const val KEY_LOCAL_NETWORK_NOTICE_URL = "localNetworkNoticeUrl"
        const val KEY_LOCAL_NETWORK_NOTICE_DENIED = "localNetworkNoticeDenied"

        /**
         * True when [backendUrl]'s host is on the local network: a private (10/8, 172.16/12,
         * 192.168/16), link-local or IPv6 unique-local address, or an mDNS ".local" name. Other
         * host names are not resolved here; reaching one that is on the LAN fails explicitly.
         */
        fun isLocalNetworkAddress(backendUrl: String): Boolean {
            val host = backendUrl.toHttpUrlOrNull()?.host ?: return false
            if (host.endsWith(".local", ignoreCase = true)) return true
            if (':' in host) {
                // OkHttp has validated and canonicalized this IPv6 literal, so InetAddress parses
                // it without a DNS lookup (this runs on the main thread).
                val address = InetAddress.getByName(host)
                val uniqueLocal = address is Inet6Address && (address.address[0].toInt() and 0xfe) == 0xfc
                return address.isSiteLocalAddress || address.isLinkLocalAddress || uniqueLocal
            }
            val octets = host.split('.').map { it.toIntOrNull() ?: return false }
            if (octets.size != 4 || octets.any { it !in 0..255 }) return false
            val (first, second) = octets
            return first == 10 ||
                (first == 172 && second in 16..31) ||
                (first == 192 && second == 168) ||
                (first == 169 && second == 254)
        }
    }
}

/** A backend on the local network, and whether local network access was just denied for it. */
private data class LocalNetworkNotice(val backendUrl: String, val denied: Boolean)

/**
 * Explains local network access in words that make sense when read aloud, before the system's
 * request (Continue asks), or after a denial, saying how to allow it later.
 */
@Composable
private fun LocalNetworkDialog(notice: LocalNetworkNotice, onContinue: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (notice.denied) R.string.local_network_denied_title else R.string.local_network_title,
                ),
            )
        },
        text = {
            Text(
                text = stringResource(
                    if (notice.denied) R.string.local_network_denied_message else R.string.local_network_message,
                    notice.backendUrl,
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = if (notice.denied) onDismiss else onContinue,
                modifier = Modifier.heightIn(min = MinTouchTarget),
            ) {
                Text(
                    text = stringResource(
                        if (notice.denied) R.string.local_network_ok else R.string.local_network_continue,
                    ),
                )
            }
        },
        dismissButton = if (notice.denied) {
            null
        } else {
            {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                    Text(text = stringResource(R.string.local_network_not_now))
                }
            }
        },
    )
}
