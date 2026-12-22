package com.simpleelektrocad.core.i18n

import com.simpleelektrocad.core.model.BlockType
import com.simpleelektrocad.core.model.ObjectPreset
import com.simpleelektrocad.core.model.OpeningKind
import com.simpleelektrocad.core.model.Standards
import com.simpleelektrocad.core.model.WallSide
import com.simpleelektrocad.core.model.WetKind
import com.simpleelektrocad.core.report.Bom

/** Names of the model's enums in the interface language (their Russian name is the key). */
val BlockType.label: String get() = tr(ru)
val Standards.InstallMethod.label: String get() = tr(ru)
val WetKind.label: String get() = tr(ru)
val com.simpleelektrocad.core.model.SmartControl.label: String get() = tr(ru)
val ObjectPreset.label: String get() = tr(ru)
val WallSide.label: String get() = tr(ru)
val OpeningKind.label: String get() = tr(ru)
val Bom.Group.label: String get() = tr(ru)
