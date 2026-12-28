package com.tumpuk.ui.core

import com.tumpuk.core.model.CapturePayload
import com.tumpuk.core.model.CaptureRejection
import com.tumpuk.core.model.CaptureResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Outcome of a share-sheet handoff, shown as a banner by the app shell. */
data class ShareOutcome(
  val message: String,
  val isError: Boolean,
  val itemId: String?,
  val id: Long,
)

/**
 * Entry point for content arriving from other apps (Android Sharesheet, future iOS share extension).
 *
 * The platform layer validates and stages files, then hands a [CapturePayload] here. Persistence
 * happens immediately — sharing never waits for the user to organize anything (PRD 7.1).
 */
class ShareIntake(
  private val container: AppContainer,
  private val scope: CoroutineScope,
) {
  private val _outcome = MutableStateFlow<ShareOutcome?>(null)
  val outcome: StateFlow<ShareOutcome?> = _outcome.asStateFlow()

  private var counter = 0L

  fun submit(payload: CapturePayload) {
    scope.launch {
      val result = runCatching { container.capture.invoke(payload) }
        .getOrElse { CaptureResult.Rejected(CaptureRejection.UNKNOWN) }
      counter += 1
      _outcome.value = when (result) {
        is CaptureResult.Saved -> ShareOutcome(
          message = if (result.deduplicated) "Already saved a moment ago" else "Saved to Inbox",
          isError = false,
          itemId = result.item.id,
          id = counter,
        )
        is CaptureResult.Rejected -> ShareOutcome(
          message = result.reason.shareMessage(),
          isError = true,
          itemId = null,
          id = counter,
        )
      }
    }
  }

  fun submitAll(payloads: List<CapturePayload>) {
    if (payloads.isEmpty()) return
    scope.launch {
      var saved = 0
      var failed = 0
      var lastId: String? = null
      var firstError: CaptureRejection? = null
      for (payload in payloads) {
        val result = runCatching { container.capture.invoke(payload) }
          .getOrElse { CaptureResult.Rejected(CaptureRejection.UNKNOWN) }
        when (result) {
          is CaptureResult.Saved -> {
            saved += 1
            lastId = result.item.id
          }
          is CaptureResult.Rejected -> {
            failed += 1
            if (firstError == null) firstError = result.reason
          }
        }
      }
      counter += 1
      _outcome.value = if (failed == 0) {
        ShareOutcome("Saved $saved item(s) to Inbox", isError = false, itemId = lastId, id = counter)
      } else {
        ShareOutcome(
          message = if (saved > 0) {
            "Saved $saved item(s), $failed failed: ${firstError?.shareMessage().orEmpty()}"
          } else {
            "Nothing was saved: ${firstError?.shareMessage().orEmpty()}"
          },
          isError = true,
          itemId = lastId,
          id = counter,
        )
      }
    }
  }

  fun consume() { _outcome.value = null }

  /** The share sheet delivered something this build cannot store; say so instead of pretending. */
  fun reportUnsupported() {
    counter += 1
    _outcome.value = ShareOutcome(
      message = "This kind of content is not supported yet — nothing was saved",
      isError = true,
      itemId = null,
      id = counter,
    )
  }
}

private fun CaptureRejection.shareMessage(): String = when (this) {
  CaptureRejection.EMPTY_PAYLOAD -> "the shared content was empty"
  CaptureRejection.UNSUPPORTED_TYPE -> "this content type is not supported yet"
  CaptureRejection.INVALID_URL -> "the shared link was not valid"
  CaptureRejection.FILE_UNAVAILABLE -> "the file could not be read"
  CaptureRejection.FILE_TOO_LARGE -> "the file is too large"
  CaptureRejection.STORAGE_UNAVAILABLE -> "storage is unavailable"
  CaptureRejection.UNKNOWN -> "an unexpected error occurred"
}
