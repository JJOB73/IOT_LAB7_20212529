package com.example.lab6_20212529.service;

import android.content.Context;
import android.os.AsyncTask;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public class AuthService {

    private static final String TAG = "AuthService";
    private static AuthService instance;
    private FirebaseAuth firebaseAuth;
    private FirebaseFirestore firestore;
    private Context context;

    // Interfaces para callbacks
    public interface LoginCallback {
        void onSuccess(FirebaseUser user);
        void onError(String errorMessage);
    }

    public interface RegisterCallback {
        void onSuccess(FirebaseUser user);
        void onError(String errorMessage);
    }

    public interface PasswordResetCallback {
        void onSuccess();
        void onError(String errorMessage);
    }

    public interface SignOutCallback {
        void onSuccess();
        void onError(String errorMessage);
    }

    private AuthService(Context context) {
        this.context = context.getApplicationContext();
        this.firebaseAuth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    /**
     * 1. Conexión e inicialización: Método que instancia el objeto de autenticación de Firebase.
     */
    public static synchronized AuthService getInstance(Context context) {
        if (instance == null) {
            instance = new AuthService(context);
        }
        return instance;
    }

    public FirebaseAuth getFirebaseAuth() {
        return firebaseAuth;
    }

    public FirebaseUser getCurrentUser() {
        return firebaseAuth.getCurrentUser();
    }

    /**
     * 2. Inicio de Sesión: Mediante correo y contraseña.
     */
    public void signInWithEmailAndPassword(String email, String password, LoginCallback callback) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = firebaseAuth.getCurrentUser();
                        if (user != null && callback != null) {
                            callback.onSuccess(user);
                        } else if (callback != null) {
                            callback.onError("Error al obtener el usuario");
                        }
                    } else {
                        if (callback != null) {
                            String errorMessage = "Error de autenticación";
                            if (task.getException() != null) {
                                errorMessage = task.getException().getMessage();
                            }
                            callback.onError(errorMessage);
                        }
                    }
                });
    }

    /**
     * 3. Recuperación de Contraseña: Mediante correo de restablecimiento.
     */
    public void sendPasswordResetEmail(String email, PasswordResetCallback callback) {
        firebaseAuth.sendPasswordResetEmail(email)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        if (callback != null) {
                            callback.onSuccess();
                        }
                    } else {
                        if (callback != null) {
                            String errorMessage = "Error al enviar el correo de recuperación";
                            if (task.getException() != null) {
                                errorMessage = task.getException().getMessage();
                            }
                            callback.onError(errorMessage);
                        }
                    }
                });
    }

    /**
     * 4. Cierre de Sesión: Botón y método para cerrar la sesión.
     */
    public void signOut(SignOutCallback callback) {
        // Cerrar sesión de Google Sign-In si está activo
        GoogleSignInOptions.Builder builder = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail();
        try {
            builder.requestIdToken(context.getString(context.getResources()
                    .getIdentifier("default_web_client_id", "string", context.getPackageName())));
        } catch (Exception ignored) {
            // Si no está configurado, continuar sin Google Sign-In
        }
        GoogleSignInClient googleSignInClient = GoogleSignIn.getClient(context, builder.build());
        
        googleSignInClient.signOut().addOnCompleteListener(task -> {
            // Cerrar sesión de Firebase
            firebaseAuth.signOut();
            if (callback != null) {
                callback.onSuccess();
            }
        });
    }

    /**
     * 5. Registro de nuevos usuarios:
     * - Valida con microservicio primero (HTTP POST)
     * - Solo crea en Firebase si el microservicio responde con éxito
     * - Guarda datos adicionales (Nombre, DNI) en Firestore
     */
    public void registerUser(String email, String password, String name, String dni, String microserviceUrl, RegisterCallback callback) {
        // Primero validar con el microservicio
        validateWithMicroservice(email, dni, microserviceUrl, new MicroserviceCallback() {
            @Override
            public void onSuccess() {
                // Si el microservicio responde con éxito, crear usuario en Firebase
                firebaseAuth.createUserWithEmailAndPassword(email, password)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                FirebaseUser user = firebaseAuth.getCurrentUser();
                                if (user != null) {
                                    // Guardar datos adicionales en Firestore
                                    saveUserDataToFirestore(user.getUid(), name, dni, email, new FirestoreCallback() {
                                        @Override
                                        public void onSuccess() {
                                            // Actualizar el nombre en el perfil de Firebase
                                            if (!name.isEmpty()) {
                                                com.google.firebase.auth.UserProfileChangeRequest profile =
                                                        new com.google.firebase.auth.UserProfileChangeRequest.Builder()
                                                                .setDisplayName(name)
                                                                .build();
                                                user.updateProfile(profile);
                                            }
                                            if (callback != null) {
                                                callback.onSuccess(user);
                                            }
                                        }

                                        @Override
                                        public void onError(String error) {
                                            // El usuario se creó pero no se guardaron los datos adicionales
                                            Log.w(TAG, "Usuario creado pero error al guardar datos: " + error);
                                            if (callback != null) {
                                                callback.onSuccess(user); // Aún así consideramos éxito
                                            }
                                        }
                                    });
                                } else {
                                    if (callback != null) {
                                        callback.onError("Error al obtener el usuario creado");
                                    }
                                }
                            } else {
                                if (callback != null) {
                                    String errorMessage = "Error al crear el usuario";
                                    if (task.getException() != null) {
                                        errorMessage = task.getException().getMessage();
                                    }
                                    callback.onError(errorMessage);
                                }
                            }
                        });
            }

            @Override
            public void onError(String errorMessage) {
                // El microservicio respondió con error, no crear usuario
                if (callback != null) {
                    callback.onError(errorMessage);
                }
            }
        });
    }

    /**
     * Valida email y DNI con el microservicio de registro mediante HTTP POST
     */
    private void validateWithMicroservice(String email, String dni, String microserviceUrl, MicroserviceCallback callback) {
        new AsyncTask<Void, Void, MicroserviceResponse>() {
            @Override
            protected MicroserviceResponse doInBackground(Void... voids) {
                HttpURLConnection connection = null;
                try {
                    URL url = new URL(microserviceUrl);
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("POST");
                    connection.setRequestProperty("Content-Type", "application/json");
                    connection.setRequestProperty("Accept", "application/json");
                    connection.setDoOutput(true);
                    connection.setConnectTimeout(10000); // 10 segundos
                    connection.setReadTimeout(10000);

                    // Crear el JSON con email y DNI
                    JSONObject jsonObject = new JSONObject();
                    jsonObject.put("email", email);
                    jsonObject.put("dni", dni);

                    // Escribir el JSON en el body de la petición
                    OutputStream outputStream = connection.getOutputStream();
                    outputStream.write(jsonObject.toString().getBytes("UTF-8"));
                    outputStream.close();

                    // Leer la respuesta
                    int responseCode = connection.getResponseCode();
                    BufferedReader reader;
                    if (responseCode >= 200 && responseCode < 300) {
                        reader = new BufferedReader(new InputStreamReader(connection.getInputStream()));
                    } else {
                        reader = new BufferedReader(new InputStreamReader(connection.getErrorStream()));
                    }

                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        response.append(line);
                    }
                    reader.close();

                    String responseBody = response.toString();
                    String errorMessage = null;
                    boolean isSuccess = false;

                    // Intentar parsear el JSON de respuesta
                    try {
                        if (responseBody != null && !responseBody.isEmpty()) {
                            JSONObject jsonResponse = new JSONObject(responseBody);
                            
                            // El microservicio usa el campo "mensaje" (en español)
                            // También verificar el campo "exitoso" para respuestas exitosas
                            if (jsonResponse.has("exitoso")) {
                                isSuccess = jsonResponse.getBoolean("exitoso");
                            }
                            
                            if (jsonResponse.has("mensaje")) {
                                String mensaje = jsonResponse.getString("mensaje");
                                if (responseCode >= 400 || !isSuccess) {
                                    errorMessage = mensaje;
                                }
                            } else if (jsonResponse.has("message")) {
                                // Fallback a inglés
                                errorMessage = jsonResponse.getString("message");
                            } else if (jsonResponse.has("error")) {
                                // Otro fallback
                                errorMessage = jsonResponse.getString("error");
                            }
                        }
                    } catch (JSONException e) {
                        // Si no se puede parsear, usar el cuerpo completo o un mensaje genérico
                        if (responseCode >= 400) {
                            if (responseBody != null && !responseBody.isEmpty()) {
                                errorMessage = responseBody;
                            } else {
                                errorMessage = "Error del servidor (HTTP " + responseCode + ")";
                            }
                        }
                    }

                    // Si el código de respuesta indica error, asegurar que tenemos un mensaje
                    if (responseCode >= 400 && errorMessage == null) {
                        errorMessage = "Error del servidor (HTTP " + responseCode + ")";
                    }

                    // Si la respuesta fue 200 pero isSuccess es false, tratarla como error
                    if (responseCode >= 200 && responseCode < 300 && !isSuccess && errorMessage == null) {
                        errorMessage = "La validación falló";
                    }

                    return new MicroserviceResponse(responseCode, errorMessage, isSuccess);

                } catch (Exception e) {
                    Log.e(TAG, "Error al comunicarse con el microservicio", e);
                    return new MicroserviceResponse(-1, "Error de conexión: " + e.getMessage());
                } finally {
                    if (connection != null) {
                        connection.disconnect();
                    }
                }
            }

            @Override
            protected void onPostExecute(MicroserviceResponse response) {
                // Verificar si el código de respuesta es exitoso Y el campo exitoso es true
                if (response.statusCode >= 200 && response.statusCode < 300 && response.isSuccess) {
                    // Éxito: el microservicio validó correctamente
                    callback.onSuccess();
                } else {
                    // Error: el microservicio rechazó la validación
                    String errorMessage = response.errorMessage != null
                            ? response.errorMessage
                            : "Error del servidor (HTTP " + response.statusCode + ")";
                    callback.onError(errorMessage);
                }
            }
        }.execute();
    }

    /**
     * Guarda los datos adicionales del usuario (Nombre, DNI) en Firestore
     */
    private void saveUserDataToFirestore(String userId, String name, String dni, String email, FirestoreCallback callback) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("name", name);
        userData.put("dni", dni);
        userData.put("email", email);

        firestore.collection("users")
                .document(userId)
                .set(userData)
                .addOnSuccessListener(aVoid -> {
                    if (callback != null) {
                        callback.onSuccess();
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onError(e.getMessage());
                    }
                });
    }

    // Clases auxiliares para respuestas
    private static class MicroserviceResponse {
        int statusCode;
        String errorMessage;
        boolean isSuccess;

        MicroserviceResponse(int statusCode, String errorMessage) {
            this.statusCode = statusCode;
            this.errorMessage = errorMessage;
            this.isSuccess = statusCode >= 200 && statusCode < 300;
        }

        MicroserviceResponse(int statusCode, String errorMessage, boolean isSuccess) {
            this.statusCode = statusCode;
            this.errorMessage = errorMessage;
            this.isSuccess = isSuccess;
        }
    }

    // Interfaces auxiliares
    private interface MicroserviceCallback {
        void onSuccess();
        void onError(String errorMessage);
    }

    private interface FirestoreCallback {
        void onSuccess();
        void onError(String errorMessage);
    }
}

