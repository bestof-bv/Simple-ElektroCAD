package com.simpleelektrocad.core

import com.simpleelektrocad.core.i18n.Lang

/** The user manual, published as PDF on the website (site/manual, see .github/workflows/pages.yml). */
object Manual {
    const val SITE = "https://bestof-bv.github.io/Simple-ElektroCAD"

    /** Direct link to the PDF manual in [lang]; every interface language has one. */
    fun pdfUrl(lang: Lang): String = "$SITE/manual/manual-${lang.code}.pdf"
}
