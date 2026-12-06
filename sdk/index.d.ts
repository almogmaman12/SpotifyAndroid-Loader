/** API 3 (javascript-v3); API 1 supports only uri, Events, Player and Notifications. */
interface SpotifyTrack { readonly uri: string; readonly name?: string; readonly artist?: string; readonly album?: string; readonly artistUris?: readonly string[]; }
declare const Spotify: {
    readonly Events: { on(event: "trackChanged", handler: (track: SpotifyTrack) => void): void };
    readonly Player: { currentTrack(): SpotifyTrack; skipNext(): void };
    readonly Notifications: { toast(message: string): void };
    readonly Storage: { get(key: string): string | null; set(key: string, value: string): void; remove(key: string): void };
    readonly Settings: { get(key: string): string | boolean | number | null };
    readonly Logs: { info(message: string): void };
};
