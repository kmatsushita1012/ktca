package com.studiomk.ktca.core.path

class KeyPath<Parent, Child>(
    val get: (Parent) -> Child,
    val set: (Parent, Child) -> Parent
)