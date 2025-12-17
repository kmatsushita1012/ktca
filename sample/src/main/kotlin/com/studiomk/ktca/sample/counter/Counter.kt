package com.studiomk.ktca.sample.counter

import com.studiomk.ktca.core.annotation.KeyPathable
import com.studiomk.ktca.core.struct.deepCopy

@KeyPathable
data class Num(var value: Int = 0){
    companion object
}
@KeyPathable
data class Container(var num: List<Num>){
    companion object
}


fun main (){
    val container1 = Container(listOf(Num()))
    val path = Container.path.num.value
    println("start")
    val container2 = deepCopy(container1)
    println("end")
    val container3 = path.set(container2, 100)
    println(path.get(container1))
    println(path.get(container2))
    println(path.get(container3))
}