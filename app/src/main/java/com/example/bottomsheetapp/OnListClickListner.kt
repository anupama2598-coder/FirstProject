package com.example.bottomsheetapp

interface OnListClickListner {
    fun onItemClickListner(pos: Int, value: String?)
    fun onItemLongClickListner(pos: Int)
}