package com.example.bottomsheetapp.RoomDB

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class GroupViewModel(private val groupDao: GroupDao) : ViewModel() {

    private val _group = MutableStateFlow<List<Group>>(emptyList())
    val groups: StateFlow<List<Group>> = _group.asStateFlow()

    init {
        viewModelScope.launch {
            groupDao.getAllGroups().collectLatest {
                _group.value = it
            }
        }
    }

    fun addGroup(name: String) {
        viewModelScope.launch {
            groupDao.insert(Group(name = name))
        }
    }
}
