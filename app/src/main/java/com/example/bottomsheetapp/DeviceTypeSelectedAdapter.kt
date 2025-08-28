package com.example.bottomsheetapp

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.UUID

class DeviceTypeSelectedAdapter(var context: Context, var deviceListModels: ArrayList<BluetoothDevice>, recyclerClickListner: OnListClickListner) : RecyclerView.Adapter<DeviceTypeSelectedAdapter.MyViewHolder>() {

    var OnListClickListner: OnListClickListner = recyclerClickListner

    override fun onCreateViewHolder(viewGroup: ViewGroup, i: Int): DeviceTypeSelectedAdapter.MyViewHolder {
        val vv: View = LayoutInflater.from(viewGroup.context).inflate(R.layout.item_device_type_list, viewGroup, false)
        return MyViewHolder(vv)
    }

    @SuppressLint("MissingPermission")
    override fun onBindViewHolder(myViewHolder: MyViewHolder, @SuppressLint("RecyclerView") i: Int) {
        myViewHolder.tv_device.text = deviceListModels[i].name

        myViewHolder.sendData.setOnClickListener{

            OnListClickListner.onItemClickListner(i, "ON")
//
        }

        //9C:9E:6E:07:2F:0E
        if (deviceListModels[i].address == "9C:9E:6E:07:2F:02") {
            OnListClickListner.onItemClickListner(i, "")
        }

        myViewHolder.itemView.setOnClickListener {
            if (deviceListModels[i].address == "9C:9E:6E:07:2F:02") {
                OnListClickListner.onItemClickListner(i, "")
            }
        }
    }

    override fun getItemCount(): Int {
        return deviceListModels.size
    }

    inner class MyViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        var tv_device: TextView = itemView.findViewById(R.id.tv_device)
        var sendData: TextView = itemView.findViewById(R.id.sendData)
    }
}