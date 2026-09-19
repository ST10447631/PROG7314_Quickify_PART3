package com.quickify.app.ui.common

import android.content.Context
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.withStyledAttributes
import com.quickify.app.R

/**
 * A horizontal stepper for the six request lifecycle steps (see [RequestStatus]).
 * Completed steps show a coral checkmark, the current step a coral dot with a ring and a bold label,
 * and upcoming steps a hollow grey dot. Set the step in XML with app:timelineStep (requested, quoted,
 * accepted, confirmed, enRoute, completed) or in code with [currentState].
 */
class StatusTimelineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private class Step(root: View) {
        val connectorLeft: View = root.findViewById(R.id.connectorLeft)
        val connectorRight: View = root.findViewById(R.id.connectorRight)
        val ring: View = root.findViewById(R.id.stepRing)
        val core: View = root.findViewById(R.id.stepCore)
        val check: View = root.findViewById(R.id.stepCheck)
        val inner: View = root.findViewById(R.id.stepInner)
        val label: TextView = root.findViewById(R.id.stepLabel)
    }

    private val steps: List<Step>

    /** The step the request is at; earlier steps show as completed, later ones as upcoming. */
    var currentState: RequestStatus = RequestStatus.REQUESTED
        set(value) {
            field = value
            render()
        }

    init {
        orientation = HORIZONTAL
        val inflater = LayoutInflater.from(context)
        steps = RequestStatus.entries.map { status ->
            val cell = inflater.inflate(R.layout.item_status_step, this, false)
            cell.findViewById<TextView>(R.id.stepLabel).setText(status.labelRes)
            addView(cell)
            Step(cell)
        }
        context.withStyledAttributes(attrs, R.styleable.StatusTimelineView) {
            val index = getInt(R.styleable.StatusTimelineView_timelineStep, 0)
            currentState = RequestStatus.entries[index.coerceIn(0, RequestStatus.entries.lastIndex)]
        }
        render()
    }

    private fun render() {
        val coral = ContextCompat.getColor(context, R.color.brand_coral)
        val track = ContextCompat.getColor(context, R.color.progress_track)
        val current = currentState.ordinal
        val last = steps.lastIndex

        steps.forEachIndexed { index, step ->
            val done = index < current
            val isCurrent = index == current

            // A connector is coral once the request has got past (or up to) it.
            step.connectorLeft.visibility = if (index == 0) View.INVISIBLE else View.VISIBLE
            step.connectorRight.visibility = if (index == last) View.INVISIBLE else View.VISIBLE
            step.connectorLeft.setBackgroundColor(if (index <= current) coral else track)
            step.connectorRight.setBackgroundColor(if (index < current) coral else track)

            step.core.setBackgroundResource(if (index > current) R.drawable.bg_step_upcoming else R.drawable.bg_pulse_core)
            step.ring.visibility = if (isCurrent) View.VISIBLE else View.GONE
            step.check.visibility = if (done) View.VISIBLE else View.GONE
            step.inner.visibility = if (isCurrent) View.VISIBLE else View.GONE

            step.label.setTextColor(
                ContextCompat.getColor(
                    context,
                    when {
                        isCurrent -> R.color.ink
                        done -> R.color.ink_secondary
                        else -> R.color.ink_muted
                    }
                )
            )
            step.label.setTypeface(null, if (isCurrent) Typeface.BOLD else Typeface.NORMAL)
        }

        contentDescription = context.getString(
            R.string.status_timeline_description,
            context.getString(currentState.labelRes),
            current + 1,
            steps.size
        )
    }
}
