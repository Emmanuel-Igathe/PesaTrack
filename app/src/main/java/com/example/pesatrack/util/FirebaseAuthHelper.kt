package com.example.pesatrack.util

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Helper to manage 100% Free Firebase Authentication & Email Verification by Google.
 */
object FirebaseAuthHelper {

    private const val TAG = "FirebaseAuthHelper"

    /**
     * Checks if Firebase is initialized in the application context.
     */
    fun isAvailable(context: Context): Boolean {
        return try {
            FirebaseApp.getApps(context).isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    private val auth: FirebaseAuth?
        get() = try {
            Firebase.auth
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Auth not initialized: ${e.message}")
            null
        }

    /**
     * Creates an account and dispatches an official Google email verification link.
     */
    suspend fun sendVerificationLink(
        email: String,
        password: String
    ): Result<String> {
        val firebaseAuth = auth ?: return Result.failure(IllegalStateException("Firebase is not initialized. Please ensure google-services.json is in the app/ folder."))

        return try {
            // Sign in or create account
            val authResult = try {
                firebaseAuth.createUserWithEmailAndPassword(email, password).await()
            } catch (e: Exception) {
                // If user already exists in Firebase, sign in to resend
                try {
                    firebaseAuth.signInWithEmailAndPassword(email, password).await()
                } catch (_: Exception) {
                    throw e
                }
            }

            val user = authResult.user
            if (user != null) {
                user.sendEmailVerification().await()
                Result.success("Verification link sent to $email by Google.")
            } else {
                Result.failure(Exception("Could not acquire Firebase user session."))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Firebase verification email error: ${e.message}", e)
            val friendlyMsg = when {
                e.message?.contains("The email address is badly formatted", ignoreCase = true) == true -> "The email address format is invalid."
                e.message?.contains("Password should be at least", ignoreCase = true) == true -> "Password must be at least 6 characters."
                                e.message?.contains("network error", ignoreCase = true) == true -> "Network error. Please check your internet connection."
                e is FirebaseAuthUserCollisionException ->
                    "This email already has a PesaTrack account with a different password. Use that password, or tap \"Sign In\" → \"Forgot Password?\" to reset it."
                else -> e.message ?: "Failed to send verification email."
            }
            Result.failure(Exception(friendlyMsg))
        }
    }

    /**
     * Resends the verification link to the currently active Firebase user.
     */
    suspend fun resendVerificationLink(): Result<String> {
        val user = auth?.currentUser ?: return Result.failure(Exception("No active session. Please try registering again."))
        return try {
            user.sendEmailVerification().await()
            Result.success("Verification email re-sent.")
        } catch (e: Exception) {
            Log.e(TAG, "Error resending verification: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Checks if the user has clicked the email verification link.
     */
    suspend fun isEmailVerified(): Boolean {
        val user = auth?.currentUser ?: return false
        return try {
            user.reload().await()
            user.isEmailVerified
        } catch (e: Exception) {
            Log.e(TAG, "Failed to reload user status: ${e.message}")
            false
        }
    }

    /**
     * Checks a password against the user's Firebase account.
     * Used after a reset: the user picks the new password on Firebase's page,
     * so Firebase is the only place that knows it. Returns false on a wrong
     * password, no internet, or no answer within 10 seconds.
     */
    suspend fun checkPassword(email: String, password: String): Boolean {
        val firebaseAuth = auth ?: return false
        return try {
            withTimeoutOrNull(10_000L) {
                firebaseAuth.signInWithEmailAndPassword(email, password).await()
                true
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "Firebase password check failed: ${e.javaClass.simpleName}")
            false
        }
    }

    /**
     * Dispatches a Google Password Reset link.
     */
    suspend fun sendPasswordReset(email: String): Result<String> {
        val firebaseAuth = auth ?: return Result.failure(IllegalStateException("Firebase is not initialized."))
        return try {
            firebaseAuth.sendPasswordResetEmail(email).await()
            Result.success("Password reset email sent to $email.")
        } catch (e: Exception) {
            Log.e(TAG, "Firebase password reset error: ${e.message}", e)
            val friendlyMsg = when {
                e.message?.contains("There is no user record", ignoreCase = true) == true -> "No account found with this email address."
                e.message?.contains("The email address is badly formatted", ignoreCase = true) == true -> "Invalid email address format."
                else -> e.message ?: "Failed to send password reset email."
            }
            Result.failure(Exception(friendlyMsg))
        }
    }
}
