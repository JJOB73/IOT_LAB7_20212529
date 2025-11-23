package com.example.lab6_20212529.service;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.storage.FirebaseStorage;
import com.google.firebase.storage.StorageReference;
import com.google.firebase.storage.UploadTask;

import java.io.File;
import java.util.UUID;

public class CloudStorage {

    private static final String TAG = "CloudStorage";
    private static CloudStorage instance;
    private FirebaseStorage firebaseStorage;
    private Context context;

    // Interfaces para callbacks
    public interface UploadCallback {
        void onSuccess(String downloadUrl, String filePath);
        void onError(String errorMessage);
        void onProgress(double progress);
    }

    public interface GetUrlCallback {
        void onSuccess(String downloadUrl);
        void onError(String errorMessage);
    }

    private CloudStorage(Context context) {
        this.context = context.getApplicationContext();
        this.firebaseStorage = FirebaseStorage.getInstance();
    }

    /**
     * 1. Conexión al servicio: Método que instancia el objeto de Firebase Storage.
     */
    public static synchronized CloudStorage getInstance(Context context) {
        if (instance == null) {
            instance = new CloudStorage(context);
        }
        return instance;
    }

    public FirebaseStorage getFirebaseStorage() {
        return firebaseStorage;
    }

    /**
     * 2. Guardar archivo: Método que sube un archivo (imagen) a Storage.
     * 
     * @param uri URI del archivo local (puede ser de galería o cámara)
     * @param folderName Carpeta donde se guardará en Storage (ej: "profiles")
     * @param fileName Nombre del archivo (null para generar automáticamente)
     * @param callback Callback para manejar el resultado
     */
    public void uploadFile(Uri uri, String folderName, @Nullable String fileName, UploadCallback callback) {
        if (uri == null) {
            if (callback != null) {
                callback.onError("URI del archivo es nulo");
            }
            return;
        }

        // Generar nombre de archivo si no se proporciona
        String finalFileName;
        if (fileName == null || fileName.isEmpty()) {
            String extension = getFileExtension(uri);
            finalFileName = UUID.randomUUID().toString() + extension;
        } else {
            finalFileName = fileName;
        }

        // Crear variables finales para usar en lambdas
        final String finalFolderName = folderName;
        final String finalFileNameForLambda = finalFileName;

        // Crear referencia en Storage: folderName/finalFileName
        StorageReference storageRef = firebaseStorage.getReference();
        StorageReference fileRef = storageRef.child(finalFolderName).child(finalFileNameForLambda);

        // Subir el archivo
        UploadTask uploadTask = fileRef.putFile(uri);

        // Monitorear el progreso
        uploadTask.addOnProgressListener(taskSnapshot -> {
            double progress = (100.0 * taskSnapshot.getBytesTransferred()) / taskSnapshot.getTotalByteCount();
            if (callback != null) {
                callback.onProgress(progress);
            }
        });

        // Manejar el resultado
        uploadTask.addOnSuccessListener(taskSnapshot -> {
            // Una vez subido, obtener la URL de descarga
            fileRef.getDownloadUrl().addOnSuccessListener(downloadUri -> {
                String downloadUrl = downloadUri.toString();
                String filePath = finalFolderName + "/" + finalFileNameForLambda;
                Log.d(TAG, "Archivo subido exitosamente: " + filePath);
                Log.d(TAG, "URL de descarga: " + downloadUrl);
                if (callback != null) {
                    callback.onSuccess(downloadUrl, filePath);
                }
            }).addOnFailureListener(e -> {
                Log.e(TAG, "Error al obtener URL de descarga", e);
                if (callback != null) {
                    callback.onError("Error al obtener URL: " + e.getMessage());
                }
            });
        }).addOnFailureListener(e -> {
            Log.e(TAG, "Error al subir archivo", e);
            if (callback != null) {
                callback.onError("Error al subir archivo: " + e.getMessage());
            }
        });
    }

    /**
     * Método sobrecargado para subir archivo con ruta de carpeta por defecto
     */
    public void uploadFile(Uri uri, UploadCallback callback) {
        uploadFile(uri, "images", null, callback);
    }

    /**
     * Método sobrecargado para subir archivo de perfil
     */
    public void uploadProfileImage(Uri uri, String userId, UploadCallback callback) {
        String fileName = "profile_" + userId + ".jpg";
        uploadFile(uri, "profiles", fileName, callback);
    }

    /**
     * 3. Obtener URL de descarga: Método que obtiene la URL pública de un archivo.
     * 
     * @param filePath Ruta del archivo en Storage (ej: "profiles/profile_123.jpg")
     * @param callback Callback para manejar el resultado
     */
    public void getDownloadUrl(String filePath, GetUrlCallback callback) {
        if (filePath == null || filePath.isEmpty()) {
            if (callback != null) {
                callback.onError("La ruta del archivo es nula o vacía");
            }
            return;
        }

        StorageReference storageRef = firebaseStorage.getReference();
        StorageReference fileRef = storageRef.child(filePath);

        fileRef.getDownloadUrl()
                .addOnSuccessListener(uri -> {
                    String downloadUrl = uri.toString();
                    Log.d(TAG, "URL obtenida exitosamente: " + downloadUrl);
                    if (callback != null) {
                        callback.onSuccess(downloadUrl);
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al obtener URL de descarga", e);
                    if (callback != null) {
                        callback.onError("Error al obtener URL: " + e.getMessage());
                    }
                });
    }

    /**
     * Eliminar un archivo de Storage
     */
    public void deleteFile(String filePath, DeleteCallback callback) {
        if (filePath == null || filePath.isEmpty()) {
            if (callback != null) {
                callback.onError("La ruta del archivo es nula o vacía");
            }
            return;
        }

        StorageReference storageRef = firebaseStorage.getReference();
        StorageReference fileRef = storageRef.child(filePath);

        fileRef.delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Archivo eliminado exitosamente: " + filePath);
                    if (callback != null) {
                        callback.onSuccess();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error al eliminar archivo", e);
                    if (callback != null) {
                        callback.onError("Error al eliminar archivo: " + e.getMessage());
                    }
                });
    }

    /**
     * Obtener extensión del archivo desde la URI
     */
    private String getFileExtension(Uri uri) {
        String path = uri.getPath();
        if (path != null && path.contains(".")) {
            return path.substring(path.lastIndexOf("."));
        }
        // Por defecto, asumir que es una imagen jpg
        return ".jpg";
    }

    // Interface auxiliar para eliminación
    public interface DeleteCallback {
        void onSuccess();
        void onError(String errorMessage);
    }
}

