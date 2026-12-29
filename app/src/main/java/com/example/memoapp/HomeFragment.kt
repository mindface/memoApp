package com.example.memoapp

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.memoapp.databinding.FragmentHomeBinding
import com.google.firebase.auth.FirebaseAuth

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var auth: FirebaseAuth
    private var showScheduleModal by mutableStateOf(false)

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        auth = FirebaseAuth.getInstance()

        // Redirect to Login if not authenticated
        if (auth.currentUser == null) {
            findNavController().navigate(R.id.action_HomeFragment_to_LoginFragment)
            return
        }

        binding.buttonToNotes.setOnClickListener {
            findNavController().navigate(R.id.action_HomeFragment_to_NoteListFragment)
        }

        binding.buttonToLogItem.setOnClickListener {
            findNavController().navigate(R.id.action_HomeFragment_to_LogItemListFragment)
        }

        binding.buttonToSchedule.setOnClickListener {
            showScheduleModal = true
        }

        binding.buttonToConcepts.setOnClickListener {
            findNavController().navigate(R.id.action_HomeFragment_to_ConceptListFragment)
        }

        binding.buttonToSymbols.setOnClickListener {
            findNavController().navigate(R.id.action_HomeFragment_to_SymbolListFragment)
        }

        binding.buttonToReformation.setOnClickListener {
            findNavController().navigate(R.id.action_HomeFragment_to_ReFormationListFragment)
        }

        binding.buttonToMeasurement.setOnClickListener {
            findNavController().navigate(R.id.action_HomeFragment_to_MeasurementListFragment)
        }

        binding.buttonToHealth.setOnClickListener {
            findNavController().navigate(R.id.action_HomeFragment_to_HealthConnectFragment)
        }

        binding.buttonLogout.setOnClickListener {
            auth.signOut()
            findNavController().navigate(R.id.action_HomeFragment_to_LoginFragment)
        }

        setupScheduleModal()
    }

    private fun setupScheduleModal() {
        binding.composeViewHomeSchedule.setContent {
            if (showScheduleModal) {
                val repository = LogItemRepository(requireContext().applicationContext)
                com.example.memoapp.ui.log.ScheduleTimelineModal(
                    logItems = repository.getAll(),
                    onDismiss = { showScheduleModal = false }
                )
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
