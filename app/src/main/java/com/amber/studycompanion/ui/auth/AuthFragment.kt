package com.amber.studycompanion.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.amber.studycompanion.R
import com.amber.studycompanion.databinding.FragmentAuthBinding
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class AuthFragment : Fragment() {

    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!

    // Shared with StudyGroupsFragment so sign-out triggers nav back
    private val viewModel: AuthViewModel by activityViewModels()

    private var isSignUpMode = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // If already signed in, skip straight to groups
        if (viewModel.currentUser != null) {
            navigateToGroups()
            return
        }

        binding.toggleAuthMode.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                isSignUpMode = (checkedId == binding.btnSignUp.id)
                binding.btnSubmitEmail.text = if (isSignUpMode) "Create Account" else "Sign In"
            }
        }
        binding.toggleAuthMode.check(binding.btnSignIn.id)

        binding.btnSubmitEmail.setOnClickListener {
            val email = binding.etEmail.text.toString()
            val password = binding.etPassword.text.toString()
            if (isSignUpMode) {
                viewModel.createAccountWithEmail(email, password)
            } else {
                viewModel.signInWithEmail(email, password)
            }
        }

        binding.btnGoogleSignIn.setOnClickListener {
            val credentialManager = CredentialManager.create(requireContext())
            val option = GetSignInWithGoogleOption.Builder(getString(R.string.default_web_client_id)).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            lifecycleScope.launch {
                try {
                    val result = credentialManager.getCredential(requireActivity(), request)
                    val credential = result.credential
                    if (credential is CustomCredential &&
                        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                        viewModel.handleGoogleIdToken(googleCred.idToken)
                    } else {
                        Snackbar.make(binding.root, "Google sign-in failed", Snackbar.LENGTH_SHORT).show()
                    }
                } catch (_: GetCredentialException) {
                    Snackbar.make(binding.root, "Google sign-in cancelled", Snackbar.LENGTH_SHORT).show()
                }
            }
        }

        viewModel.authState.observe(viewLifecycleOwner) { state ->
            when (state) {
                is AuthState.Loading -> {
                    binding.progressBar.visibility = View.VISIBLE
                    binding.tvError.visibility = View.GONE
                    binding.btnSubmitEmail.isEnabled = false
                    binding.btnGoogleSignIn.isEnabled = false
                }
                is AuthState.Success -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSubmitEmail.isEnabled = true
                    binding.btnGoogleSignIn.isEnabled = true
                    viewModel.resetState()
                    navigateToGroups()
                }
                is AuthState.Error -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSubmitEmail.isEnabled = true
                    binding.btnGoogleSignIn.isEnabled = true
                    binding.tvError.visibility = View.VISIBLE
                    binding.tvError.text = state.message
                }
                is AuthState.Idle -> {
                    binding.progressBar.visibility = View.GONE
                    binding.btnSubmitEmail.isEnabled = true
                    binding.btnGoogleSignIn.isEnabled = true
                }
            }
        }
    }

    private fun navigateToGroups() {
        findNavController().navigate(R.id.action_auth_to_groups)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
