package com.studiomk.ktca.core.architecture

import com.studiomk.ktca.core.path.CasePath
import com.studiomk.ktca.core.path.KeyPath

abstract class Reducer<State, Action> {

    open fun reduce(state: State, action: Action): Pair<State, Effect<Action>> =
        throw NotImplementedError("reduce must be implemented")

    operator fun plus(other: Reducer<State, Action>): Reducer<State, Action> {
        val self = this
        return object : Reducer<State, Action>() {
            override fun reduce(state: State, action: Action): Pair<State, Effect<Action>> {
                val (s1, e1) = self.reduce(state, action)
                val (s2, e2) = other.reduce(s1, action)
                return s2 to Effect.merge(e1, e2)
            }
        }
    }
}

class Reduce<S, A>(
    private val block: (S, A) -> Pair<S, Effect<A>>
) : Reducer<S, A>() {
    override fun reduce(state: S, action: A): Pair<S, Effect<A>> = block(state, action)
}

fun <ParentState, ParentAction, ChildState, ChildAction> Reduce<ParentState, ParentAction>.ifLet(
    state: KeyPath<ParentState, ChildState>,
    action: CasePath<ParentAction, ChildAction>,
    reducer: Reducer<ChildState, ChildAction>
): Reducer<ParentState, ParentAction> {
    return (object : Reducer<ParentState, ParentAction>() {
        override fun reduce(parentState: ParentState, parentAction: ParentAction): Pair<ParentState, Effect<ParentAction>> {
            val childAction = action.get(parentAction) ?: return parentState to Effect.none()
            val childState = state.get(parentState) ?: return parentState to Effect.none()

            val (newChildState, childEffect) = reducer.reduce(childState, childAction)
            val newParentState = state.set(parentState, newChildState)
            val newParentEffect = childEffect.map { action.set(it) }

            return newParentState to newParentEffect
        }
    }) + this
}


class Scope<ParentState, ParentAction, ChildState, ChildAction>(
    private val state: KeyPath<ParentState, ChildState>,
    private val action: CasePath<ParentAction, ChildAction>,
    private val reducer: Reducer<ChildState, ChildAction>
) : Reducer<ParentState, ParentAction>() {
    override fun reduce(parentState: ParentState, parentAction: ParentAction): Pair<ParentState, Effect<ParentAction>> {
        val childAction = action.get(parentAction) ?: return parentState to Effect.none()
        val childState = state.get(parentState) ?: return parentState to Effect.none()

        val (newChildState, childEffect) = reducer.reduce(childState, childAction)
        val newParentState = state.set(parentState, newChildState)
        val newParentEffect = childEffect.map { action.set(it) }

        return newParentState to newParentEffect
    }
}