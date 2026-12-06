package com.mobicode.agent
// SANDBOX-ONLY: the Ubuntu org.json (2009) has no JSONArray.remove(int); Android and org.json>=2013 do. Kotlin picks a member over an extension, so this is inert wherever the member exists.
fun org.json.JSONArray.remove(index: Int): Any? {
    val f = org.json.JSONArray::class.java.declaredFields.first { java.util.List::class.java.isAssignableFrom(it.type) }
    f.isAccessible = true
    @Suppress("UNCHECKED_CAST") return (f.get(this) as MutableList<Any?>).removeAt(index)
}
