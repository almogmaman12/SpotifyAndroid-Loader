/** Experimental API 1. Each track-change event runs in a fresh isolate. */
interface SpotifyTrack { readonly uri: string; }
declare const Spotify: {
    readonly Events: { on(event: "trackChanged", handler: (track: SpotifyTrack) => void): void };
    readonly Player: { currentTrack(): SpotifyTrack };
    readonly Notifications: { toast(message: string): void };
};
