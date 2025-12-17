package com.studiomk.ktca.core.path

class CasePath<Parent, Child>(
    val get: (Parent) -> Child?,
    val set: (Child) -> Parent
)
