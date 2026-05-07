package com.example.queuem.ui.theme.Institute

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.queuem.ui.auth.AuthViewModel
import com.example.queuem.ui.theme.QueueMTheme
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Locale

@SuppressLint("MissingPermission")
fun getCurrentLocation(context: Context, onLocationFetched: (String) -> Unit) {
    val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
        .addOnSuccessListener { location ->
            if (location != null) {
                val geocoder = Geocoder(context, Locale.getDefault())
                try {
                    val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    val address = addresses?.firstOrNull()?.getAddressLine(0) ?: "${location.latitude}, ${location.longitude}"
                    onLocationFetched(address)
                } catch (e: Exception) {
                    onLocationFetched("${location.latitude}, ${location.longitude}")
                }
            } else {
                onLocationFetched("Location not found")
            }
        }
}

data class Institution(
    val id: String,
    val name: String,
    val type: String,
    val distance: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSelectionScreen(
    onInstitutionSelected: (Institution) -> Unit = {},
    onActiveRequestDetected: () -> Unit = {},
    authViewModel: AuthViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    queueViewModel: com.example.queuem.ui.queue.QueueViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val user by authViewModel.currentUser.collectAsState()
    val institutions by queueViewModel.institutions.collectAsState()
    val activeRequest by queueViewModel.activeRequest.collectAsState()

    // Redirect if active request exists
    LaunchedEffect(activeRequest) {
        if (activeRequest != null) {
            android.util.Log.d("LocationSelection", "Active request detected: ${activeRequest?.id}, ticket: ${activeRequest?.ticketNumber}")
            onActiveRequestDetected()
        }
    }
    
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var currentLocation by remember { mutableStateOf("Fetching location...") }
    
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasLocationPermission = permissions.values.all { it }
        if (hasLocationPermission) {
            getCurrentLocation(context) { currentLocation = it }
        }
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            getCurrentLocation(context) { currentLocation = it }
        }
    }

    // Fetch user details from Firestore
    LaunchedEffect(user) {
        user?.let { firebaseUser ->
            // Only set defaults if current state is empty to prevent flickering
            if (fullName.isEmpty()) fullName = firebaseUser.displayName ?: ""
            if (username.isEmpty()) username = firebaseUser.email?.substringBefore("@") ?: ""
            
            val result = authViewModel.getUserDetails(firebaseUser.uid)
            if (result.isSuccess) {
                val data = result.getOrNull()
                data?.let {
                    val firestoreName = it["name"] as? String
                    val firestoreUsername = it["username"] as? String
                    
                    if (!firestoreName.isNullOrBlank()) fullName = firestoreName
                    if (!firestoreUsername.isNullOrBlank()) username = firestoreUsername
                }
            }
        }
    }
    
    // Ensure institutions are fetched if list is empty
    LaunchedEffect(Unit) {
        if (institutions.isEmpty()) {
            queueViewModel.fetchInstitutions()
        }
    }
    
    
    var expanded by remember { mutableStateOf(false) }
    var selectedInstitution by remember { mutableStateOf<Institution?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Join a Queue") },
                actions = {
                    IconButton(onClick = { authViewModel.logout() }) {
                        Icon(Icons.Default.Logout, contentDescription = "Logout")
                    }
                }
            )
        }
    ) { paddingValues ->
        if (!hasLocationPermission) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOff,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        "Location Access Required",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "This app needs location access to find nearby institutions and manage your queue status effectively.",
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(onClick = {
                        launcher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }) {
                        Text("Grant Permission")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Your Profile (Read-only)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Full Name") },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                OutlinedTextField(
                    value = username,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Username") },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Text(
                    text = "Current Status",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = currentLocation,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("My GPS Location") },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                // Institute Dropdown
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedInstitution?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Select Institute") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                        modifier = Modifier.menuAnchor(),
                        leadingIcon = { Icon(Icons.Default.Business, contentDescription = null) }
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        institutions.forEach { institution ->
                            DropdownMenuItem(
                                text = { 
                                    Column {
                                        Text(institution.name)
                                        Text(institution.type, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                onClick = {
                                    selectedInstitution = institution
                                    expanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        selectedInstitution?.let { onInstitutionSelected(it) }
                    },
                    enabled = selectedInstitution != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Text("Proceed to Services", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LocationSelectionScreenPreview() {
    QueueMTheme {
        LocationSelectionScreen()
    }
}
