package com.studiomk.ktca.core.architecture

import com.studiomk.ktca.core.path.KeyPath
import com.studiomk.ktca.core.path.CasePath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

interface StoreOf<State, Action> {
    val stateFlow: StateFlow<State>
    fun send(action: Action)

    fun <ChildState, ChildAction> optionalScope(
        state: KeyPath<State, ChildState>,
        action: CasePath<Action, ChildAction>,
    ): ScopedStore<ChildState,ChildAction>?{
        val current = stateFlow.value
        val childState = state.get(current) ?: return null
        val childStateFlow = stateFlow
            .mapNotNull { state.get(it) }
            .distinctUntilChanged()
            .stateIn(
                CoroutineScope(Dispatchers.Main),
                SharingStarted.Eagerly,
                initialValue = childState
            )
        return ScopedStore<ChildState, ChildAction>(
            stateFlow = childStateFlow,
            sendAction = { childAction ->
                this.send(action.set(childAction))
            }
        )
    }

    fun <ChildState, ChildAction>scope(
        keyPath: KeyPath<State, ChildState>,
        casePath: CasePath<Action, ChildAction>,
    ): ScopedStore<ChildState, ChildAction>?{

        val current = stateFlow.value
        val childState = keyPath.get(current) ?: return null

        val childStateFlow = stateFlow
            .mapNotNull { keyPath.get(it) }
            .distinctUntilChanged()
            .stateIn(
                CoroutineScope(Dispatchers.Main),
                SharingStarted.Eagerly,
                initialValue = childState
            )
        return ScopedStore<ChildState, ChildAction>(
            stateFlow = childStateFlow,
            sendAction = { childAction ->
                this.send(casePath.set(childAction))
            }
        )
    }
}

class ScopedStore<ChildState, ChildAction>(
    override val stateFlow: StateFlow<ChildState>,
    private val sendAction: (ChildAction) -> Unit
) : StoreOf<ChildState, ChildAction> {

    override fun send(action: ChildAction) {
        sendAction(action)
    }
}


class Store<State, Action>(
    initialState: State,
    private val reducer: Reducer<State, Action>,
    private val logger: ((String) -> Unit)? = null,
) : StoreOf<State, Action> {

    private val _state = MutableStateFlow(initialState)
    override val stateFlow: StateFlow<State> = _state
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    private val runningJobs = mutableMapOf<Any, kotlinx.coroutines.Job>()

    override fun send(action: Action) {
        val (newState, effect) = reducer.reduce(_state.value, action)
        _state.value = newState

        handleEffect(effect)
    }

    private fun handleEffect(effect: Effect<Action>) {
        if (effect.children.isNotEmpty()) {
            effect.children.forEach { childEffect ->
                launchEffectJob(childEffect)
            }
        } else {
            launchEffectJob(effect)
        }
    }

    private fun launchEffectJob(effect: Effect<Action>) {
        effect.jobKey?.let { key ->
            if (isCancelEffect(effect)) {
                runningJobs[key]?.cancel()
                runningJobs.remove(key)
                return
            }

            // 既存ジョブがあればキャンセル
            runningJobs[key]?.cancel()
        }

        val job = coroutineScope.launch {
            effect.flow.collect { newAction ->
                send(newAction)
            }
        }

        effect.jobKey?.let { key ->
            runningJobs[key] = job
        }
    }

    private fun isCancelEffect(effect: Effect<*>): Boolean {
        return effect.flow == emptyFlow<Any>() && effect.jobKey != null
    }
}
