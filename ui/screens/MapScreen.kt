package mx.edu.utng.scv.doloreshidalgoturismo.ui.screens

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import kotlinx.coroutines.launch
import mx.edu.utng.scv.doloreshidalgoturismo.data.model.PlaceEntity
import mx.edu.utng.scv.doloreshidalgoturismo.ui.components.DrawerContent
import mx.edu.utng.scv.doloreshidalgoturismo.ui.components.PlaceDialog
import mx.edu.utng.scv.doloreshidalgoturismo.ui.components.PlacesList
import mx.edu.utng.scv.doloreshidalgoturismo.ui.viewmodel.MapViewModel


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    viewModel: MapViewModel
) {
    val context = LocalContext.current
    val errorMessage by viewModel.errorMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    // Observar los lugares desde el ViewModel
    val places by viewModel.places.collectAsState()
    val showDialog by viewModel.showDialog.collectAsState()
    val selectedPlace by viewModel.selectedPlace.collectAsState()
    val statistics by viewModel.placeStatistics.collectAsState()

    // Estado del Drawer
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    // Estado del mapa (centrado en Dolores Hidalgo)
    val doloreshidalgoCenter = LatLng(21.1560, -100.9318)
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(doloreshidalgoCenter, 14f)
    }

    var searchQuery by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    val filteredPlaces = remember(places, searchQuery) {
        if (searchQuery.isBlank()) {
            places
        } else {
            places.filter { place ->
                place.name.contains(searchQuery, ignoreCase = true) ||
                        place.description.contains(searchQuery, ignoreCase = true) ||
                        place.category.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerContent(
                    statistics = statistics,
                    onCloseDrawer = {
                        scope.launch { drawerState.close() }
                    },
                    onExportData = {

                    },
                    onImportData = {
                        scope.launch {
                            // Por ahora solo mostrar mensaje
                            Toast.makeText(
                                context,
                                "Función de importación en desarrollo",
                                Toast.LENGTH_SHORT
                            ).show()
                            drawerState.close()
                        }
                    }
                )
            }
        }
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text("Turismo Dolores Hidalgo") },
                    actions = {
                        IconButton(onClick = { showSearchBar = !showSearchBar }) {
                            Icon(Icons.Default.Search, contentDescription = "Buscar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
                if (showSearchBar) {
                    SearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onSearch = { },
                        active = false,
                        onActiveChange = { },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        placeholder = { Text("Buscar lugares...") }
                    ) { }
                }
            },
            floatingActionButton = {
                // Botón para agregar nuevo lugar en el centro del mapa
                FloatingActionButton(
                    onClick = {
                        viewModel.showAddDialog(cameraPositionState.position.target)
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Agregar lugar")
                }
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Mapa de Google
                GoogleMap(
                    modifier = Modifier.fillMaxSize(),
                    cameraPositionState = cameraPositionState,
                    properties = MapProperties(
                        isMyLocationEnabled = false // Cambiar a true si necesitas ubicación
                    ),
                    uiSettings = MapUiSettings(
                        zoomControlsEnabled = true,
                        myLocationButtonEnabled = false
                    ),
                    onMapLongClick = { latLng ->
                        // Agregar marcador con pulsación larga
                        viewModel.showAddDialog(latLng)
                    }
                ) {
                    // Dibujar marcadores para cada lugar
                    places.forEach { place ->
                        val position = LatLng(place.latitude, place.longitude)
                        Marker(
                            state = MarkerState(position = position),
                            title = place.name,
                            snippet = place.description,
                            onInfoWindowClick = {
                                viewModel.showEditDialog(place)
                            }
                        )
                    }
                }

                // Lista de lugares en la parte inferior
                PlacesList(
                    places = filteredPlaces,
                    onPlaceClick = { place ->
                        cameraPositionState.position = CameraPosition.fromLatLngZoom(
                            LatLng(place.latitude, place.longitude),
                            16f
                        )
                    },
                    onEditClick = { place -> viewModel.showEditDialog(place) },
                    onDeleteClick = { place -> viewModel.deletePlace(place) },
                    onFavoriteClick = { place -> viewModel.toggleFavorite(place) }
                )

                // Diálogo para agregar/editar lugar
                if (showDialog) {
                    PlaceDialog(
                        place = selectedPlace,
                        onDismiss = { viewModel.dismissDialog() },
                        onSave = { name, description, latLng, category, color ->
                            if (selectedPlace != null) {
                                // Editar lugar existente
                                viewModel.updatePlace(
                                    selectedPlace!!.copy(
                                        name = name,
                                        description = description,
                                        latitude = latLng.latitude,
                                        longitude = latLng.longitude,
                                        category = category,
                                        markerColor = color
                                    )
                                )
                            } else {
                                // Agregar nuevo lugar
                                viewModel.addPlace(name, description, latLng, category, color)
                            }
                        }
                    )
                }
            }
        }
    }
}

