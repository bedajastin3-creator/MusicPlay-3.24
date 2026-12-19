package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R

const val MAX_REVIEW_COMMENT_LENGTH = 500

/**
 * Interactive rating request popup styled strictly with MusicPlay's existing MaterialTheme
 * tokens so it blends seamlessly in both dark and light themes without hardcoded palettes.
 */
@Composable
fun RatingRequestDialog(
    onSubmitReview: (rating: Int, comment: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRating by rememberSaveable { mutableIntStateOf(0) }
    var comment by rememberSaveable { mutableStateOf("") }
    var showValidationError by rememberSaveable { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colorScheme.surfaceContainer,
            tonalElevation = 6.dp,
            border = BorderStroke(1.5.dp, colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .imePadding()
                .testTag("rating_request_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Brand icon badge matching InAppUpdatePromptDialog
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primary.copy(alpha = 0.16f))
                        .border(
                            width = 1.dp,
                            color = colorScheme.primary.copy(alpha = 0.35f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = stringResource(R.string.rating_logo_content_desc),
                        tint = colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Main heading
                Text(
                    text = stringResource(R.string.rating_dialog_title),
                    style = typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("rating_dialog_title")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Main message body
                Text(
                    text = stringResource(R.string.rating_dialog_message),
                    style = typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive five-star row (all initially empty, MusicPlay accent color on selection)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rating_stars_row"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (star in 1..5) {
                        val isStarSelected = star <= selectedRating
                        val starTint by animateColorAsState(
                            targetValue = if (isStarSelected) {
                                colorScheme.primary
                            } else {
                                colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            },
                            animationSpec = tween(durationMillis = 180),
                            label = "rating_star_tint_$star"
                        )
                        val starScale by animateFloatAsState(
                            targetValue = if (isStarSelected) 1.08f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "rating_star_scale_$star"
                        )

                        IconButton(
                            onClick = {
                                selectedRating = star
                                showValidationError = false
                            },
                            modifier = Modifier
                                .testTag("rating_star_$star")
                                .semantics { selected = isStarSelected }
                        ) {
                            Icon(
                                imageVector = if (isStarSelected) {
                                    Icons.Rounded.Star
                                } else {
                                    Icons.Rounded.StarOutline
                                },
                                contentDescription = stringResource(
                                    R.string.rating_star_content_desc,
                                    star
                                ),
                                tint = starTint,
                                modifier = Modifier
                                    .size(36.dp)
                                    .scale(starScale)
                            )
                        }
                    }
                }

                // Rating feedback caption or inline validation message
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    this@Column.AnimatedVisibility(
                        visible = selectedRating in 1..5,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(120))
                    ) {
                        val ratingLabelRes = when (selectedRating) {
                            1 -> R.string.rating_label_1
                            2 -> R.string.rating_label_2
                            3 -> R.string.rating_label_3
                            4 -> R.string.rating_label_4
                            else -> R.string.rating_label_5
                        }
                        Text(
                            text = "${stringResource(ratingLabelRes)} • $selectedRating / 5",
                            style = typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.primary,
                            modifier = Modifier.testTag("rating_selection_label")
                        )
                    }
                    this@Column.AnimatedVisibility(
                        visible = showValidationError && selectedRating == 0,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(120))
                    ) {
                        Text(
                            text = stringResource(R.string.rating_validation_error),
                            style = typography.labelMedium,
                            color = colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("rating_validation_error")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Comment section heading
                Text(
                    text = stringResource(R.string.rating_comment_title),
                    style = typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                )

                // Rounded comment input styled consistently with MusicPlay input fields
                OutlinedTextField(
                    value = comment,
                    onValueChange = { next ->
                        comment = next.take(MAX_REVIEW_COMMENT_LENGTH)
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.rating_comment_placeholder),
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            style = typography.bodyMedium
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colorScheme.primary,
                        unfocusedBorderColor = colorScheme.outline.copy(alpha = 0.45f),
                        focusedContainerColor = colorScheme.surface,
                        unfocusedContainerColor = colorScheme.surface,
                        focusedTextColor = colorScheme.onSurface,
                        unfocusedTextColor = colorScheme.onSurface,
                        cursorColor = colorScheme.primary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .testTag("rating_comment_input")
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${comment.length} / $MAX_REVIEW_COMMENT_LENGTH",
                    style = typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rating_comment_counter")
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Primary Submit Review CTA matching InAppUpdatePromptDialog button style
                Button(
                    onClick = {
                        if (selectedRating !in 1..5) {
                            showValidationError = true
                        } else {
                            onSubmitReview(selectedRating, comment.trim())
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("submit_review_button")
                ) {
                    Text(
                        text = stringResource(R.string.rating_submit_button),
                        style = typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Subtle Maybe Later dismissal button
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("maybe_later_button")
                ) {
                    Text(
                        text = stringResource(R.string.rating_maybe_later),
                        style = typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
