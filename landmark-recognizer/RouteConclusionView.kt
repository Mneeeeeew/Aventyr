package ua.aventyr.integration

import android.view.View
import android.widget.TextView
import org.json.JSONException
import org.json.JSONObject

object RouteConclusionView {
    /** Bind a report already loaded off the UI thread. Pass the ID of the route shown on screen. */
    fun bind(view: TextView, reportJson: String, routeId: String? = null) {
        val conclusion = text(reportJson, routeId)
        view.text = conclusion.orEmpty()
        view.visibility = if (conclusion == null) View.GONE else View.VISIBLE
    }

    fun text(reportJson: String, routeId: String? = null): String? {
        val report = try {
            JSONObject(reportJson)
        } catch (_: JSONException) {
            return null
        }
        if (routeId == null) return report.message("conclusion")

        val routes = report.optJSONArray("routes") ?: return null
        for (index in 0 until routes.length()) {
            val route = routes.optJSONObject(index) ?: continue
            if (route.optString("route_id") == routeId) {
                return route.message("conclusion") ?: route.message("reason")
            }
        }
        return null
    }

    private fun JSONObject.message(key: String): String? =
        (opt(key) as? String)?.trim()?.takeIf { it.isNotEmpty() }
}
