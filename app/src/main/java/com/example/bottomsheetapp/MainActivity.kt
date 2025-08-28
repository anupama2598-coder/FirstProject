package com.example.bottomsheetapp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bottomsheetapp.RoomDB.DatabaseProvider
import com.example.bottomsheetapp.RoomDB.GroupViewModel
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Atiny85-> controller , ble hm10
 */
class MainActivity : AppCompatActivity() {

    private lateinit var viewModel: GroupViewModel

    private lateinit var mBluetoothAdapter: BluetoothAdapter
    private  val REQUEST_ENABLE_BT = 1
    private lateinit var mHandler: Handler
    private lateinit var mLEScanner: BluetoothLeScanner
    private lateinit var settings: ScanSettings
    private lateinit var filters: List<ScanFilter>
    private var mGatt: BluetoothGatt? = null
    lateinit var selectedAdress: String

    var bottomSheetDialog: BottomSheetDialog? = null
    lateinit var bottomSheetRecyclerView: RecyclerView

    var deviceListModels: ArrayList<BluetoothDevice> = ArrayList()
    lateinit var deviceTypeSelectedAdapter: DeviceTypeSelectedAdapter
    lateinit var btn_send: Button
    lateinit var btn_scan: Button
    lateinit var create_group_btn: Button

    lateinit var bluetoothManager: BluetoothManager
    lateinit var mWriteCharacteristic: BluetoothGattCharacteristic
    lateinit var conn_tv: TextView

    lateinit var sendServiceUuID: UUID
    var counter: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val dao = DatabaseProvider.getDatabase(this).groupDao()
        viewModel = GroupViewModel(dao)

        btn_scan = findViewById<Button>(R.id.showSheetButton)
        conn_tv = findViewById<TextView>(R.id.conn_tv)
        create_group_btn = findViewById<Button>(R.id.create_group_btn)

        mHandler = Handler()

        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            Toast.makeText(
                this, "BLE Not Supported",
                Toast.LENGTH_SHORT
            ).show()
        }
        bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        mBluetoothAdapter = bluetoothManager!!.adapter

        btn_scan.setOnClickListener(View.OnClickListener {
            if (mBluetoothAdapter == null || !mBluetoothAdapter!!.isEnabled) {
                val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                startActivityForResult(enableBtIntent, REQUEST_ENABLE_BT)
            } else {
                if (Build.VERSION.SDK_INT >= 21) {
                    mLEScanner = mBluetoothAdapter!!.bluetoothLeScanner
                    settings = ScanSettings.Builder()
                        .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                        .build()
                    filters = ArrayList()
                }
                deviceListModels.clear()
                showBottomSheet()
                scanLeDevice(true)
            }
        })

        if (ContextCompat.checkSelfPermission(
                this@MainActivity,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            if (ActivityCompat.shouldShowRequestPermissionRationale(
                    this@MainActivity,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            ) {
                ActivityCompat.requestPermissions(
                    this@MainActivity,
                    arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), 1
                )

                if ((Build.VERSION.SDK_INT >= 31)) {
                    ActivityCompat.requestPermissions(
                        this@MainActivity,
                        arrayOf(Manifest.permission_group.NEARBY_DEVICES), 1
                    )
                }
            } else {
                ActivityCompat.requestPermissions(
                    this@MainActivity,
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1
                )
            }
        }
        requestBlePermissions(this@MainActivity, 102)

        create_group_btn.setOnClickListener {
            groupDialog()
        }




    }




    private fun groupDialog() {
        val view = layoutInflater.inflate(R.layout.group_dialog_layout, null)
        val groupDialog = Dialog(this)
        groupDialog.setCancelable(true)
        groupDialog.setContentView(view)
        groupDialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val grpEditText = groupDialog.findViewById<EditText>(R.id.grp_edit_text)
        val grpSubmit = groupDialog.findViewById<Button>(R.id.grp_button)

        grpSubmit.setOnClickListener {

            val name = grpEditText.text.toString()
            if (name.isNotBlank()) {
                viewModel.addGroup(name)
                grpEditText.text.clear()
            }
        }

        viewModel.groups.collectIn(this) { groups ->
            Log.d("Groups", groups.joinToString { it.name })
        }

     groupDialog.show()
    }

    private fun <T> StateFlow<T>.collectIn(
        lifecycleOwner: LifecycleOwner,
        collector: (T) -> Unit) {
        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                collect {
                    collector(it)
                }
            }
        }
    }

    @SuppressLint("InflateParams")
    fun showBottomSheet() {
        val view = layoutInflater.inflate(R.layout.bottom_sheet_dialog, null)
        bottomSheetDialog = BottomSheetDialog(this)
        bottomSheetDialog?.setContentView(view)

        bottomSheetRecyclerView = view.findViewById(R.id.itemRecyclerView)
        bottomSheetRecyclerView.layoutManager = LinearLayoutManager(this)

        deviceTypeSelectedAdapter = DeviceTypeSelectedAdapter(
            this,
            deviceListModels,
            object : OnListClickListner {
                @SuppressLint("MissingPermission")
                override fun onItemClickListner(pos: Int, value: String?) {
                    Toast.makeText(this@MainActivity, "Connected : " + deviceListModels[pos].name + " " + pos, Toast.LENGTH_SHORT).show()
                    conn_tv.visibility = View.VISIBLE
                    conn_tv.text = "Connected : " + deviceListModels[pos].name
                    val btDevice = deviceListModels[pos]
                    connectToDevice(btDevice)
                    selectedAdress = deviceListModels[pos].address
                    Log.d("address", selectedAdress)
                    bottomSheetDialog?.dismiss()

                    if(value=="ON"){
                        Log.d("actual data", "ON")
                        try {
                            for (i in mGatt?.getServices()!!.indices) {
                                val ServiceUUiD: UUID = mGatt?.getServices()?.get(i)!!.uuid
                                println("dadaUUid  " + mGatt?.getServices()?.get(i)!!.uuid)
                                println("dadaUUid  str  $ServiceUUiD")
                                writeCustomCharacteristic("ON", ServiceUUiD)
                                viewModel.addGroup(value)
                            }
                        } catch (e: Exception) {
                            println("failed   $e")
                        }
                        viewModel.groups.collectIn(this@MainActivity) { groups ->
                            Log.d("Groups", groups.joinToString { it.name })
                        }

                    }

                }

                override fun onItemLongClickListner(pos: Int) {

                }
            })





        bottomSheetRecyclerView.adapter = deviceTypeSelectedAdapter
        bottomSheetDialog?.show()
    }



    @SuppressLint("MissingPermission")
    override fun onResume() {
        super.onResume()
        if (mBluetoothAdapter == null || !mBluetoothAdapter!!.isEnabled) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            startActivityForResult(enableBtIntent, REQUEST_ENABLE_BT)
        } else {
            if (Build.VERSION.SDK_INT >= 21) {
                mLEScanner = mBluetoothAdapter!!.bluetoothLeScanner
                settings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()
                filters = ArrayList()
            }
            scanLeDevice(true)
        }
    }

    override fun onPause() {
        super.onPause()
        if (mBluetoothAdapter != null && mBluetoothAdapter!!.isEnabled) {
            scanLeDevice(false)
        }
    }

    @SuppressLint("MissingPermission")
    override fun onDestroy() {
        if (mGatt == null) {
            return
        }
        mGatt!!.close()
        mGatt = null
        super.onDestroy()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQUEST_ENABLE_BT) {
            if (resultCode == RESULT_CANCELED) {
                //Bluetooth not enabled.
                finish()
                return
            }
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    @SuppressLint("MissingPermission")
    private fun scanLeDevice(enable: Boolean) {
        if (enable) {
            mHandler!!.postDelayed({
                if (Build.VERSION.SDK_INT < 21) {
                    mBluetoothAdapter!!.stopLeScan(mLeScanCallback)
                } else {
                    mLEScanner!!.stopScan(mScanCallback)
                }
            }, SCAN_PERIOD)
            if (Build.VERSION.SDK_INT < 21) {
                mBluetoothAdapter!!.startLeScan(mLeScanCallback)
            } else {
                mLEScanner!!.startScan(filters, settings, mScanCallback)
            }
        } else {
            if (Build.VERSION.SDK_INT < 21) {
                mBluetoothAdapter!!.stopLeScan(mLeScanCallback)
            } else {
                mLEScanner!!.stopScan(mScanCallback)
            }
        }
    }

    @SuppressLint("MissingSuperCall")
    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>,
        grantResults: IntArray
    ) {
        when (requestCode) {
            1 -> {
                if (grantResults.size > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    if (ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.ACCESS_FINE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        Toast.makeText(this, "Permission Granted", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(this, "Permission Denied", Toast.LENGTH_SHORT).show()
                }
                return
            }
        }
    }

    private val mScanCallback: ScanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val setdataname = LinkedHashSet<String>()
            if (!result.device.name.isNullOrBlank()) {
                deviceListModels.add(result.device)
                deviceListModels = ArrayList(deviceListModels.distinctBy { it.address })
                deviceTypeSelectedAdapter.notifyDataSetChanged()
            }


        }

        override fun onBatchScanResults(results: List<ScanResult>) {
            for (sr in results) {
                Log.i("ScanResult - Results", sr.toString())
                println("ScanResult - Results  tara$sr")
            }
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("Scan Failed", "Error Code: $errorCode")
        }
    }

    private val mLeScanCallback =
        BluetoothAdapter.LeScanCallback { device, rssi, scanRecord ->
            runOnUiThread {
                Log.i("onLeScan", device.toString())
                // sharedPreferences.edit().putString("deviceAutoConnect", String.valueOf(device));
                connectToDevice(device)
            }
        }


    @SuppressLint("MissingPermission")
    fun connectToDevice(device: BluetoothDevice) {
        if (mGatt == null) {
            mGatt = device.connectGatt(this, true, gattCallback)
            scanLeDevice(false)
        }
    }

    private val gattCallback: BluetoothGattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            Log.i("onConnectionStateChange", "Status: $status")
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    Log.i("gattCallback", "STATE_CONNECTED")
                    println("connectkosish   " + "step2 connect   ")
                    gatt.discoverServices()
                    conn_tv!!.visibility = View.VISIBLE
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    println("connectkosish   " + "step2 Failed")
                    Log.e("gattCallback", "STATE_DISCONNECTED")
                }

                else -> Log.e("gattCallback", "STATE_OTHER")
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val services = gatt.services
            Log.i("onServicesDiscovered", services.toString())
            gatt.readCharacteristic(services[1].characteristics[0])
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                println(String(characteristic.value))
            } else {
                println("error during read")
            }

            val value = characteristic.value.toString()
            Log.e(
                "TAG",
                "onCharacteristicRead: " + value + " UUID " + characteristic.uuid.toString()
            )
        }


        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            println("AbUUod saffaafterpack   $status  $counter")
            Thread {
                try {
                    Thread.sleep(2200)
                } catch (e: InterruptedException) {
                    e.printStackTrace()
                } finally {
                    characteristic.uuid
                    //writeCustomCharacteristic(sendColor, sendServiceUuID);
                }
            }.start()
        }

        fun writeCustomCharacteristic(Value: String?, uuidId: UUID?) {
            if (mBluetoothAdapter == null || mGatt == null) {
                Log.w(ContentValues.TAG, "BluetoothAdapter not initialized")
                return
            }

            val mCustomService = mGatt!!.getService(uuidId)
            if (mCustomService == null) {
                Log.w(ContentValues.TAG, "Custom BLE Service not found")
                return
            }
            mWriteCharacteristic = mCustomService.characteristics[0]
            Log.d("svgdfghdfhf", mCustomService.characteristics[0].toString())
            mWriteCharacteristic.setValue(Value)
            //            if (mGatt.writeCharacteristic(mWriteCharacteristic) == false) {
//                Log.w(TAG, "Failed to write characteristic");
//
//            } else {
//                System.out.println("dadadada    " + "true");
//            }
        }
    }


    @SuppressLint("MissingPermission")
    fun writeCustomCharacteristic(Value: String?, uuidId: UUID) {
        if (mBluetoothAdapter == null || mGatt == null) {
            Log.w(ContentValues.TAG, "BluetoothAdapter not initialized")
            return
        }

        val mCustomService = mGatt!!.getService(uuidId)
        println("nownownow uuidIduuidId  $uuidId")
        if (mCustomService == null) {
            Log.w(ContentValues.TAG, "Custom BLE Service not found")
            return
        }

        for (i in mCustomService.characteristics.indices) {
            mWriteCharacteristic = mCustomService.characteristics[i]
            println("nownownow  anupa " + mCustomService.characteristics[i])
            Log.d("dsdshdhsdhjdhjdhjd", mWriteCharacteristic.toString())

            mWriteCharacteristic.setValue(Value)
        }

        if (mGatt!!.writeCharacteristic(mWriteCharacteristic) == false) {
            Log.w(ContentValues.TAG, "Failed to write characteristic")
        } else {
            println("dadadada    " + "true")
        }
    }

    companion object {
        private const val SCAN_PERIOD: Long = 10000
        private val BLE_PERMISSIONS = arrayOf(
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )

        private val ANDROID_12_BLE_PERMISSIONS = arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_FINE_LOCATION,
        )

        fun requestBlePermissions(activity: Activity, requestCode: Int) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ActivityCompat.requestPermissions(
                activity,
                ANDROID_12_BLE_PERMISSIONS,
                requestCode
            )
            else ActivityCompat.requestPermissions(activity, BLE_PERMISSIONS, requestCode)
        }
    }
}