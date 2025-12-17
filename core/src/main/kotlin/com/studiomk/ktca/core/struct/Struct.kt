package com.studiomk.ktca.core.struct

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

inline fun <reified T> deepCopy(obj: T, gson: Gson = Gson()): T {
    val json = gson.toJson(obj)
    return gson.fromJson(json, object : TypeToken<T>() {}.type)
}
