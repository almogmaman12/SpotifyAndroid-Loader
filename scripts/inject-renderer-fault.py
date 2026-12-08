"""Inject a single scoped renderer failure into a disposable engineering build.

Run only in a throwaway build checkout, after saving the ordinary artifact.
No validation flag or forced failure is built into the normal loader.
"""

from pathlib import Path


def inject(source: str) -> str:
    declaration = '    private static boolean incompatible;'
    call = (
        '                try { return NativeComponentSlot.render(host, mount.recipe, '
        'slot.descriptor.large, () -> suppress(slot, mount)); }'
    )
    if source.count(declaration) != 1 or source.count(call) != 1 or "validationFaultIssued" in source:
        raise SystemExit("Renderer fault fixture needs an exact, unmodified adapter")
    return source.replace(declaration, declaration + "\n    private static boolean validationFaultIssued;").replace(
        call,
        """                try {
                    if (!validationFaultIssued && slot.descriptor == INLINE
                            && mount.recipe.mode == UiSlotContribution.Mode.REPLACE
                            && "Lyrics Studio".equals(mount.recipe.title)) {
                        validationFaultIssued = true;
                        Log.d(TAG, "Validation only: forcing inline renderer failure");
                        throw new IllegalStateException("Validation-only render failure");
                    }
                    return NativeComponentSlot.render(host, mount.recipe, slot.descriptor.large,
                            () -> suppress(slot, mount));
                }""",
    )


if __name__ == "__main__":
    target = Path("extensions/extension/src/main/java/app/spicetify/extension/spotify/extensions/NativeComposeComponents.java")
    target.write_text(inject(target.read_text(encoding="utf-8")), encoding="utf-8", newline="\n")
