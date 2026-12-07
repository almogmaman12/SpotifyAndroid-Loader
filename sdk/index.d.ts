/** API 7 (javascript-v7); API 1 supports only uri, Events, Player and Notifications. */
interface SpotifyTrack { readonly uri: string; readonly name?: string; readonly artist?: string; readonly album?: string; readonly artistUris?: readonly string[]; readonly contextUri?: string; readonly trackUid?: string; readonly occurrenceChanged?: boolean; readonly actionKey?: string; }
declare const Spotify: {
    readonly Events: { on(event: "trackChanged" | "contextChanged" | "startup" | "timer" | "occurrenceChanged" | "pageAction", handler: (track: SpotifyTrack) => void): void };
    readonly Player: { currentTrack(): SpotifyTrack; skipNext(): void; state(): { readonly track: SpotifyTrack; readonly contextUri: string | null }; playContext(uri: string): void };
    readonly Playlists: { current(): { readonly uri: string; readonly total: number; readonly loading: boolean; readonly tracks: readonly string[]; readonly scanned?: number; readonly complete?: boolean; readonly position?: number | null; readonly positionStatus?: 'unique' | 'ambiguous' | 'incomplete' | 'notFound'; readonly previous?: string | null; readonly next?: string | null; readonly order?: 'playablePlaylist' } | null; page(offset?: number, limit?: number): { readonly offset: number; readonly tracks: readonly (string | null)[]; readonly total: number; readonly complete: boolean } | null };
    readonly Library: { snapshot(): { readonly items: readonly {readonly uri:string; readonly name:string; readonly kind:'playlist'|'album'; readonly trackCount:number|null}[]; readonly loading:boolean; readonly limit:number } | null; extended(): { readonly items: readonly {readonly uri:string;readonly name:string;readonly kind:'playlist'|'album'|'artist';readonly trackCount:number|null}[];readonly loading:boolean;readonly limit:number;readonly scanned:number;readonly total:number|null;readonly complete:boolean } | null; likedSongs(): {readonly tracks:readonly (string|null)[];readonly total:number;readonly complete:boolean} | null };
    readonly Volume: { get(): {readonly current:number;readonly min:number;readonly max:number;readonly fixed:boolean;readonly scope:'androidMedia'} | null; set(level:number):void };
    readonly Notifications: { toast(message: string): void };
    readonly Storage: { get(key: string): string | null; set(key: string, value: string): void; remove(key: string): void };
    readonly Settings: { get(key: string): string | boolean | number | null };
    readonly Logs: { info(message: string): void };
};
