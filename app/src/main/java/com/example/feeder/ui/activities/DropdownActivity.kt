package com.example.feeder.ui.activities
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.SpannableString
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.feeder.R
import com.example.feeder.data.factory.ViewModelFactory
import com.example.feeder.data.body.AddDtNameBody
import com.example.feeder.data.response.ConsumerResponse
import com.example.feeder.service.remote.RetrofitClient
import com.example.feeder.data.repositories.DropdownRepository
import com.example.feeder.data.viewModel.DropdownViewModel
import com.example.feeder.databinding.ActivityDropdownBinding
import com.example.feeder.databinding.DialogAddDtBinding
import com.example.feeder.custom.adapter.ConsumerListAdapter
import com.example.feeder.utils.PrefManager

class DropdownActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDropdownBinding
    private lateinit var prefManager: PrefManager
    private var addDtDialog: AlertDialog? = null


    private val dropdownViewModel: DropdownViewModel by viewModels {
        ViewModelFactory { DropdownViewModel(DropdownRepository(RetrofitClient.getServices())) }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityDropdownBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.btnDeleteDt.visibility = View.GONE
        prefManager = PrefManager(this)
        setSupportActionBar(binding.toolbar)
        val titleText = "PhiTech"
        val spannable = SpannableString(titleText)
        supportActionBar?.title = spannable
        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { _, insets ->
            binding.headerView.setPadding(0, insets.getInsets(WindowInsetsCompat.Type.systemBars()).top, 0, 0)
            insets
        }

        binding.btnDtAction.setOnClickListener {

            val substation = binding.substation.text.toString().trim()
            val feederId = binding.feederIdSpin.text.toString().trim()

            if (substation.isEmpty()) {
                Toast.makeText(this, "Please select Substation ", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (feederId.isEmpty()) {
                Toast.makeText(this, "Please select Feeder ID", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            showAddDtDialog()
        }

        binding.btnlist.setOnClickListener {

            val feederId = binding.feederIdSpin.text.toString().trim()

            if (feederId.isEmpty()) {
                Toast.makeText(this, "Please select feeder", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val token = prefManager.getAccessToken()
            if (token.isNullOrEmpty()) {
                Toast.makeText(this, "Session expired, login again", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            dropdownViewModel.fetchConsumerList(token, feederId)
        }

        binding.btnDeleteDt.setOnClickListener {

            val dtName = binding.dtname.text.toString().trim()

            if (dtName.isEmpty()) {
                Toast.makeText(this, "Please select DT Name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            AlertDialog.Builder(this)
                .setTitle("Delete DT")
                .setMessage("Are you sure you want to delete DT \"$dtName\"?")
                .setPositiveButton("Yes") { _, _ ->

                    val token = prefManager.getAccessToken()
                    if (token.isNullOrEmpty()) {
                        Toast.makeText(this, "Session expired", Toast.LENGTH_SHORT).show()
                        return@setPositiveButton
                    }

                    dropdownViewModel.deleteDt(token, dtName)
                }
                .setNegativeButton("No", null)
                .show()
        }
        setupObservers()
        setupSwipeToRefresh()
        callSubstationApi()
    }

    private fun callSubstationApi() {
        val token = prefManager.getAccessToken()
        if (token.isNullOrEmpty()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        showShimmer(true)
        dropdownViewModel.fetchSubstations(token)
    }

    private fun setupObservers() {

        dropdownViewModel.substationList.observe(this) {
            showShimmer(false)
            if (it.isNotEmpty()) setupSubstationDropdown(it)
        }

        dropdownViewModel.feederList.observe(this) {
            setupFeederDropdown(it)
        }

        dropdownViewModel.dtNameList.observe(this) {
            setupDtNameDropdown(it)
        }

        dropdownViewModel.addDtResult.observe(this) { result ->

            result.onSuccess {
                Toast.makeText(this, it.resMessage, Toast.LENGTH_SHORT).show()

                addDtDialog?.dismiss()
                addDtDialog = null

                binding.dtname.setText("")

                dropdownViewModel.fetchDtNames(
                    "Bearer ${prefManager.getAccessToken()}",
                    binding.feederIdSpin.text.toString()
                )
            }

            result.onFailure {
                Toast.makeText(
                    this,
                    it.message ?: "Failed to add DT",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }


        dropdownViewModel.consumerList.observe(this) { list ->

            if (list.isEmpty()) {
                Toast.makeText(this, "No data found", Toast.LENGTH_SHORT).show()
            } else {
                getConsumerList(list)
            }
        }

        dropdownViewModel.consumerData.observe(this) { data ->
            openConsumerDetailsActivity(data)
        }


        dropdownViewModel.isLoading.observe(this) { loading ->
            if (loading) {

            }
        }

        dropdownViewModel.errorMessage.observe(this) { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        dropdownViewModel.deleteResult.observe(this) { result ->

            result.onSuccess { msg ->
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

                binding.dtname.setText("")

                binding.btnDeleteDt.visibility = View.GONE

                dropdownViewModel.fetchDtNames(
                    prefManager.getAccessToken() ?: "",
                    binding.feederIdSpin.text.toString()
                )
            }

            result.onFailure {
                Toast.makeText(
                    this,
                    it.message ?: "Delete failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupSubstationDropdown(list: List<String>) {
        val adapter = ArrayAdapter(
            this,
            R.layout.custom_dropdown,
            list
        )
        adapter.setDropDownViewResource(R.layout.custom_dropdown)
        binding.substation.apply {
            setAdapter(adapter)
            threshold = 0
            isFocusable = true
            isFocusableInTouchMode = true

            setOnTouchListener { _, _ ->
                showDropDown()
                false
            }

            setOnItemClickListener { _, _, pos, _ ->
                val token = prefManager.getAccessToken() ?: return@setOnItemClickListener
                dropdownViewModel.fetchFeederIds(token, list[pos])
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupFeederDropdown(list: List<String>) {
        val adapter = ArrayAdapter(
            this,
            R.layout.custom_dropdown,
            list
        )
        adapter.setDropDownViewResource(R.layout.custom_dropdown)

        binding.feederIdSpin.apply {
            setAdapter(adapter)
            threshold = 0   // 👈 Important fix
            isFocusable = true
            isFocusableInTouchMode = true

            setOnTouchListener { _, _ ->
                showDropDown()
                false
            }

            setOnItemClickListener { _, _, pos, _ ->
                val token = prefManager.getAccessToken() ?: return@setOnItemClickListener
                dropdownViewModel.fetchDtNames(token, list[pos])
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupDtNameDropdown(list: List<String>) {

        val adapter = ArrayAdapter(
            this,
            R.layout.custom_dropdown,
            list
        )
        adapter.setDropDownViewResource(R.layout.custom_dropdown)

        binding.dtname.apply {
            setAdapter(adapter)
            threshold = 0   // 👈 Important fix
            isFocusable = true
            isFocusableInTouchMode = true

            setOnTouchListener { _, _ ->
                showDropDown()
                false
            }

            setOnItemClickListener { _, _, _, _ ->
                binding.btnDeleteDt.visibility = View.VISIBLE
            }
        }
    }

    private fun openConsumerDetailsActivity(data: ConsumerResponse.ResData.Data) {

        val intent = Intent(this, ConsumerDetailsActivity::class.java)

        intent.putExtra("consumerNumber", data.consumerNumber ?: "-")
        intent.putExtra("dtcName", data.dtC_Name ?: "-")
        intent.putExtra("meterNumber", data.meterNumber ?: "-")
        intent.putExtra("mobileNo", data.mobileNo?.toString() ?: "-")   // ✅ FIX
        intent.putExtra("feederName", data.feeder_Name ?: "-")
        intent.putExtra("substationName", data.substation_Name ?: "-")
        intent.putExtra("divisionName", data.division_Name ?: "-")
        intent.putExtra("circleName", data.circle_Name ?: "-")
        intent.putExtra("phase", data.phase ?: "-")
        intent.putExtra("voltage", data.voltage?.toString() ?: "-")     // ✅ FIX
        intent.putExtra("sanctionedLoad", data.sanctionedLoad?.toString() ?: "-") // ✅ FIX
        intent.putExtra("feederId", data.feederId ?: "-")
        intent.putExtra("regionName", data.region_Name ?: "-")
        intent.putExtra("zoneName", data.zone_Name ?: "-")
        intent.putExtra("createdOn", data.createdOn ?: "-")
        intent.putExtra("consumerStatus", data.consumerStatus ?: "-")

        startActivity(intent)
    }

    private fun getConsumerList(list: List<String>) {

        if (list.isEmpty()) {
            Toast.makeText(this, "No consumer found", Toast.LENGTH_SHORT).show()
            return
        }

        val dialogView = layoutInflater.inflate(R.layout.dailog_list, null)

        val recyclerView = dialogView.findViewById<RecyclerView>(R.id.rvlist)

        recyclerView.layoutManager = LinearLayoutManager(this)

        recyclerView.adapter = ConsumerListAdapter(list) { consumerNo ->

            val token = prefManager.getAccessToken()
            val dtcName = binding.dtname.text.toString()

            if (token.isNullOrEmpty()) {
                Toast.makeText(this, "Session expired", Toast.LENGTH_SHORT).show()
                return@ConsumerListAdapter
            }
            dropdownViewModel.fetchConsumer(token, consumerNo, dtcName)
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.show()

        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private fun showAddDtDialog() {

        val dialogBinding = DialogAddDtBinding.inflate(layoutInflater)

        val dialog = AlertDialog.Builder(this)
            .setView(dialogBinding.root)
            .setCancelable(true)
            .create()

        addDtDialog = dialog

        dialogBinding.btnDtAction.setOnClickListener {

            val dtName = dialogBinding.dtname.text.toString().trim()

            if (dtName.isEmpty()) {
                Toast.makeText(this, "Enter DT Name", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val body = AddDtNameBody(
                DTC_Name = dtName,
                feederID = binding.feederIdSpin.text.toString(),
                feeder_Name = binding.feederIdSpin.text.toString(),
                substation_Name = binding.substation.text.toString()
            )

            val token = "Bearer ${prefManager.getAccessToken()}"

            dropdownViewModel.addDt(token, body)
        }

        dialog.show()
    }


    private fun setupSwipeToRefresh() {
        binding.swipeRefresh.setOnRefreshListener {
            binding.substation.setText("")
            binding.feederIdSpin.setText("")
            binding.dtname.setText("")
            binding.btnDeleteDt.visibility = View.GONE

            binding.substation.setAdapter(null)
            binding.feederIdSpin.setAdapter(null)
            binding.dtname.setAdapter(null)

            dropdownViewModel.clearFeederList()
            dropdownViewModel.clearDtNameList()

            callSubstationApi()
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun showShimmer(show: Boolean) {
        binding.shimmerViewContainer.visibility = if (show) View.VISIBLE else View.GONE
        if (show) binding.shimmerViewContainer.startShimmer()
        else binding.shimmerViewContainer.stopShimmer()
    }
}
