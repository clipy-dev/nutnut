package dev.clipy.nutnut.ui

import android.content.Context
import dev.clipy.nutnut.R
import dev.clipy.nutnut.logic.FieldError

fun fieldErrorText(context: Context, error: FieldError): String = when (error) {
    FieldError.NameBlank -> context.getString(R.string.err_name)
    FieldError.ModelBlank -> context.getString(R.string.err_model)
    FieldError.UrlBlank -> context.getString(R.string.err_url_blank)
    FieldError.UrlScheme -> context.getString(R.string.err_url_scheme)
    FieldError.UrlHost -> context.getString(R.string.err_url_host)
    FieldError.UrlQuery -> context.getString(R.string.err_url_query)
    FieldError.KeyInvalid -> context.getString(R.string.err_key)
}
