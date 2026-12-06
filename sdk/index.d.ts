/** API 4 (javascript-v4); API 1 supports only uri, Events, Player and Notifications. */
interface SpotifyTrack { readonly uri: string; readonly name?: string; readonly artist?: string; readonly album?: string; readonly artistUris?: readonly string[]; readonly contextUri?: string; }
declare const Spotify: {
    readonly Events: { on(event: "trackChanged" | "contextChanged", handler: (track: SpotifyTrack) => void): void };
    readonly Player: { currentTrack(): SpotifyTrack; skipNext(): void; state(): { readonly track: SpotifyTrack; readonly contextUri: string | null }; playContext(uri: string): void };
    readonly Playlists: { current(): { readonly uri: string; readonly total: number; readonly loading: boolean; readonly tracks: readonly string[] } | null };
    readonly Notifications: { toast(message: string): void };
    readonly Storage: { get(key: string): string | null; set(key: string, value: string): void; remove(key: string): void };
    readonly Settings: { get(key: string): string | boolean | number | null };
    readonly Logs: { info(message: string): void };
};
