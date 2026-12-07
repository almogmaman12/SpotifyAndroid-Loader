# 1.9.15 device follow-up

During combined validation, screenshots showed Playback Inspector with track and duration but missing position/shuffle/repeat, and its native queue page had no counts or revision. Queue Manager could not review an entry. This is direct evidence of unavailability at that moment, despite earlier reported successful native snapshots. Do not infer a queue cap, missing revision or protocol mismatch without further evidence. Native shuffle/repeat commands were subsequently reported working; writes and reads are separate.

The next build exposes fixed, process-local status categories under Developer tools → Native playback fields / Last native queue read. No identifiers, playback values or raw response bytes are included. No queue edit restrictions are loosened; no missing field is fabricated. Retest after the combined feature checks, then use the diagnostic categories to choose the next fix. This is diagnostic instrumentation, not a verified retrieval repair.
