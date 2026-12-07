package app.spicetify.extension.spotify.extensions;

import java.util.Objects;

/** Immutable observed identity, not a mutable player-state reference or guessed occurrence. */
final class PageActionState {
    private final String uri,uid,context;
    private PageActionState(Esperanto.PlayerState state){
        uri=state.trackUri;uid=state.trackUid;context=state.contextUri;
    }
    static PageActionState capture(Esperanto.PlayerState state){
        return playable(state)?new PageActionState(state):null;
    }
    private static boolean playable(Esperanto.PlayerState state){
        return state!=null&&!state.advertisement&&!state.episode&&state.trackUri!=null
            &&state.trackUri.matches("spotify:track:[A-Za-z0-9]{22}");
    }
    boolean matches(Esperanto.PlayerState latest){
        return playable(latest)&&uri.equals(latest.trackUri)
            &&Objects.equals(uid,latest.trackUid)&&Objects.equals(context,latest.contextUri);
    }
}
