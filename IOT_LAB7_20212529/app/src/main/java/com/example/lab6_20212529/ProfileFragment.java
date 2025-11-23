package com.example.lab6_20212529;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.io.FileOutputStream;
import java.io.OutputStream;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.lab6_20212529.service.AuthService;
import com.example.lab6_20212529.service.CloudStorage;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textview.MaterialTextView;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.io.InputStream;

public class ProfileFragment extends Fragment {

    private static final int PERMISSION_REQUEST_CAMERA = 100;
    private static final int PERMISSION_REQUEST_STORAGE = 101;

    private AuthService authService;
    private CloudStorage cloudStorage;
    private FirebaseFirestore firestore;

    private ShapeableImageView imageProfile;
    private MaterialButton buttonChangeImage;
    private MaterialTextView textUserName;
    private MaterialTextView textUserEmail;
    private MaterialTextView textUserDni;
    private LinearProgressIndicator progressIndicator;

    private FirebaseUser currentUser;
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<String> permissionLauncher;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        authService = AuthService.getInstance(requireContext());
        cloudStorage = CloudStorage.getInstance(requireContext());
        firestore = FirebaseFirestore.getInstance();

        imageProfile = view.findViewById(R.id.imageProfile);
        buttonChangeImage = view.findViewById(R.id.buttonChangeImage);
        textUserName = view.findViewById(R.id.textUserName);
        textUserEmail = view.findViewById(R.id.textUserEmail);
        textUserDni = view.findViewById(R.id.textUserDni);
        progressIndicator = view.findViewById(R.id.progressIndicator);

        currentUser = authService.getCurrentUser();
        if (currentUser == null) {
            // Si no hay usuario, no deberíamos estar aquí
            return;
        }

        setupImagePickers();
        loadUserData();
        loadProfileImage();

        buttonChangeImage.setOnClickListener(v -> showImageSourceDialog());
    }

    @Override
    public void onResume() {
        super.onResume();
        // Recargar la imagen del perfil cuando el fragment vuelve a ser visible
        // Esto asegura que se muestre la imagen más reciente después de subirla
        if (currentUser != null && isAdded()) {
            loadProfileImage();
        }
    }

    private void setupImagePickers() {
        // Launcher para seleccionar imagen de la galería
        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        Uri imageUri = result.getData().getData();
                        if (imageUri != null) {
                            uploadProfileImage(imageUri);
                        }
                    }
                }
        );

        // Launcher para tomar foto con la cámara
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        // La cámara puede devolver la foto como Bitmap en extras o como URI
                        Intent data = result.getData();
                        if (data != null && data.getExtras() != null) {
                            // Foto capturada como Bitmap
                            Bitmap photo = (Bitmap) data.getExtras().get("data");
                            if (photo != null) {
                                // Convertir Bitmap a URI temporal
                                Uri imageUri = getImageUri(photo);
                                if (imageUri != null) {
                                    uploadProfileImage(imageUri);
                                }
                            }
                        } else if (data != null && data.getData() != null) {
                            // Foto capturada como URI (Android 12+)
                            Uri imageUri = data.getData();
                            uploadProfileImage(imageUri);
                        }
                    }
                }
        );

        // Launcher para permisos
        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (isGranted) {
                        // Permiso concedido, continuar con la acción
                    } else {
                        Toast.makeText(requireContext(), "Se necesita permiso para acceder a la galería", Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void showImageSourceDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.title_select_image_source)
                .setItems(new String[]{
                        getString(R.string.option_camera),
                        getString(R.string.option_gallery)
                }, (dialog, which) -> {
                    if (which == 0) {
                        // Cámara
                        openCamera();
                    } else if (which == 1) {
                        // Galería
                        openGallery();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void openCamera() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.CAMERA);
            return;
        }

        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(requireContext().getPackageManager()) != null) {
            cameraLauncher.launch(intent);
        } else {
            Toast.makeText(requireContext(), "No se pudo abrir la cámara", Toast.LENGTH_SHORT).show();
        }
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        imagePickerLauncher.launch(intent);
    }

    private void uploadProfileImage(Uri imageUri) {
        if (currentUser == null || imageUri == null) {
            return;
        }

        progressIndicator.setVisibility(View.VISIBLE);
        progressIndicator.setProgress(0);

        // Mostrar imagen localmente mientras se sube
        try {
            InputStream inputStream = requireContext().getContentResolver().openInputStream(imageUri);
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            if (bitmap != null) {
                imageProfile.setImageBitmap(bitmap);
            }
            if (inputStream != null) {
                inputStream.close();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Subir imagen a Firebase Storage
        String userId = currentUser.getUid();
        cloudStorage.uploadProfileImage(imageUri, userId, new CloudStorage.UploadCallback() {
            @Override
            public void onSuccess(String downloadUrl, String filePath) {
                // Verificar que el fragment esté adjunto antes de usar el contexto
                if (!isAdded() || getContext() == null) {
                    return;
                }
                
                progressIndicator.setVisibility(View.GONE);
                
                // Guardar URL en Firestore
                saveProfileImageUrl(downloadUrl, filePath);
                
                // Cargar la imagen inmediatamente después de subirla
                // Esto evita tener que esperar a que Firestore se actualice
                Glide.with(requireContext())
                        .load(downloadUrl)
                        .skipMemoryCache(false)
                        .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                        .placeholder(R.mipmap.ic_launcher)
                        .error(R.mipmap.ic_launcher)
                        .into(imageProfile);
                
                // Mostrar toast con el link de almacenamiento
                String message = getString(R.string.message_profile_image_uploaded, downloadUrl);
                Toast.makeText(getContext(), message, Toast.LENGTH_LONG).show();
            }

            @Override
            public void onError(String errorMessage) {
                // Verificar que el fragment esté adjunto antes de usar el contexto
                if (!isAdded() || getContext() == null) {
                    return;
                }
                
                progressIndicator.setVisibility(View.GONE);
                Toast.makeText(getContext(), R.string.error_profile_image_upload, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onProgress(double progress) {
                // Verificar que el fragment esté adjunto antes de actualizar la UI
                if (!isAdded() || progressIndicator == null) {
                    return;
                }
                
                int progressPercent = (int) progress;
                progressIndicator.setProgressCompat(progressPercent, true);
            }
        });
    }

    private void saveProfileImageUrl(String downloadUrl, String filePath) {
        if (currentUser == null) {
            Log.e("ProfileFragment", "currentUser es null, no se puede guardar URL");
            return;
        }

        DocumentReference userRef = firestore.collection("users").document(currentUser.getUid());
        
        // Usar set con merge para asegurar que el documento exista
        // Esto crea el documento si no existe, o actualiza solo los campos especificados si existe
        Map<String, Object> updateData = new HashMap<>();
        updateData.put("profileImageUrl", downloadUrl);
        updateData.put("profileImagePath", filePath);
        
        Log.d("ProfileFragment", "Intentando guardar URL en Firestore: " + downloadUrl);
        userRef.set(updateData, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    Log.d("ProfileFragment", "URL de imagen guardada exitosamente en Firestore: " + downloadUrl);
                    // URL guardada exitosamente en Firestore
                    // Recargar la imagen desde Firestore para asegurar sincronización
                    if (isAdded() && getContext() != null) {
                        loadProfileImage();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("ProfileFragment", "Error al guardar URL en Firestore: " + e.getMessage(), e);
                    // Error al guardar, pero la imagen ya está en Storage
                    // La imagen ya se cargó directamente desde downloadUrl en onSuccess
                });
    }

    private void loadUserData() {
        if (currentUser == null) {
            return;
        }

        // Cargar email desde Firebase Auth
        textUserEmail.setText(currentUser.getEmail() != null ? currentUser.getEmail() : "N/A");
        
        // Cargar nombre desde Firestore
        DocumentReference userRef = firestore.collection("users").document(currentUser.getUid());
        userRef.get().addOnSuccessListener(documentSnapshot -> {
            // Verificar que el fragment esté adjunto antes de actualizar la UI
            if (!isAdded() || getContext() == null) {
                return;
            }
            
            if (documentSnapshot != null && documentSnapshot.exists()) {
                String name = documentSnapshot.getString("name");
                String dni = documentSnapshot.getString("dni");
                
                if (!TextUtils.isEmpty(name)) {
                    textUserName.setText(name);
                } else {
                    // Usar displayName de Firebase Auth como fallback
                    String displayName = currentUser.getDisplayName();
                    textUserName.setText(displayName != null ? displayName : "Usuario");
                }
                
                if (!TextUtils.isEmpty(dni)) {
                    textUserDni.setText(dni);
                } else {
                    textUserDni.setText("N/A");
                }
            } else {
                // Si no existe en Firestore, usar datos de Auth
                String displayName = currentUser.getDisplayName();
                textUserName.setText(displayName != null ? displayName : "Usuario");
                textUserDni.setText("N/A");
            }
        }).addOnFailureListener(e -> {
            // Verificar que el fragment esté adjunto antes de mostrar el error
            if (!isAdded() || getContext() == null) {
                return;
            }
            
            Toast.makeText(getContext(), R.string.error_profile_load, Toast.LENGTH_SHORT).show();
            String displayName = currentUser.getDisplayName();
            textUserName.setText(displayName != null ? displayName : "Usuario");
        });
    }

    private void loadProfileImage() {
        if (currentUser == null) {
            Log.e("ProfileFragment", "currentUser es null, no se puede cargar imagen");
            return;
        }

        DocumentReference userRef = firestore.collection("users").document(currentUser.getUid());
        Log.d("ProfileFragment", "Cargando imagen del perfil desde Firestore para usuario: " + currentUser.getUid());
        
        userRef.get().addOnSuccessListener(documentSnapshot -> {
            // Verificar que el fragment esté adjunto antes de actualizar la UI
            if (!isAdded() || getContext() == null || imageProfile == null) {
                Log.w("ProfileFragment", "Fragment no adjunto, no se puede cargar imagen");
                return;
            }
            
            if (documentSnapshot != null && documentSnapshot.exists()) {
                String imageUrl = documentSnapshot.getString("profileImageUrl");
                Log.d("ProfileFragment", "Documento existe. profileImageUrl: " + imageUrl);
                
                if (!TextUtils.isEmpty(imageUrl)) {
                    Log.d("ProfileFragment", "Cargando imagen con Glide desde URL: " + imageUrl);
                    // Cargar imagen usando Glide
                    // Usar la URL completa directamente desde Firestore
                    Glide.with(requireContext())
                            .load(imageUrl)
                            .skipMemoryCache(false)
                            .diskCacheStrategy(DiskCacheStrategy.ALL)
                            .placeholder(R.mipmap.ic_launcher)
                            .error(R.mipmap.ic_launcher)
                            .listener(new RequestListener<android.graphics.drawable.Drawable>() {
                                @Override
                                public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<android.graphics.drawable.Drawable> target, boolean isFirstResource) {
                                    Log.e("ProfileFragment", "Error al cargar imagen con Glide: " + (e != null ? e.getMessage() : "null"), e);
                                    return false;
                                }

                                @Override
                                public boolean onResourceReady(android.graphics.drawable.Drawable resource, Object model, Target<android.graphics.drawable.Drawable> target, DataSource dataSource, boolean isFirstResource) {
                                    Log.d("ProfileFragment", "Imagen cargada exitosamente con Glide");
                                    return false;
                                }
                            })
                            .into(imageProfile);
                } else {
                    Log.d("ProfileFragment", "No se encontró profileImageUrl en Firestore (campo vacío o null)");
                    // Usar foto de perfil de Google si está disponible
                    Uri photoUri = currentUser.getPhotoUrl();
                    if (photoUri != null) {
                        Glide.with(requireContext())
                                .load(photoUri)
                                .placeholder(R.mipmap.ic_launcher)
                                .error(R.mipmap.ic_launcher)
                                .into(imageProfile);
                    }
                }
            } else {
                // Usar foto de perfil de Google si está disponible
                Uri photoUri = currentUser.getPhotoUrl();
                if (photoUri != null) {
                    Glide.with(requireContext())
                            .load(photoUri)
                            .placeholder(R.mipmap.ic_launcher)
                            .error(R.mipmap.ic_launcher)
                            .into(imageProfile);
                }
            }
        }).addOnFailureListener(e -> {
            Log.e("ProfileFragment", "Error al obtener documento de Firestore: " + e.getMessage(), e);
            
            // Verificar que el fragment esté adjunto antes de cargar imagen
            if (!isAdded() || getContext() == null || imageProfile == null) {
                return;
            }
            
            // En caso de error, intentar cargar foto de Google
            Uri photoUri = currentUser.getPhotoUrl();
            if (photoUri != null) {
                Log.d("ProfileFragment", "Cargando foto de Google como fallback");
                Glide.with(requireContext())
                        .load(photoUri)
                        .placeholder(R.mipmap.ic_launcher)
                        .error(R.mipmap.ic_launcher)
                        .into(imageProfile);
            }
        });
    }

    /**
     * Convierte un Bitmap a URI para poder subirlo a Firebase Storage
     */
    private Uri getImageUri(Bitmap bitmap) {
        Uri imageUri = null;
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "profile_temp_" + System.currentTimeMillis() + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES);
                imageUri = requireContext().getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            } else {
                File imagesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
                File imageFile = new File(imagesDir, "profile_temp_" + System.currentTimeMillis() + ".jpg");
                imageUri = Uri.fromFile(imageFile);
            }
            
            if (imageUri != null) {
                OutputStream outputStream = requireContext().getContentResolver().openOutputStream(imageUri);
                if (outputStream != null) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream);
                    outputStream.close();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return imageUri;
    }
}

