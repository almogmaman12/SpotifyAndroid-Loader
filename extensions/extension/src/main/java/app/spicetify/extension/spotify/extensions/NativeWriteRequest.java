package app.spicetify.extension.spotify.extensions;

/** Fixed, local-only request shapes; no unrestricted route or arbitrary protobuf access. */
final class NativeWriteRequest {
    final String method;
    final byte[] body;
    NativeWriteRequest(String method,byte[] body){this.method=method;this.body=body;}
    static String scope(String command){
        if(command==null)return null;
        if(command.matches("(shuffle|repeatContext|repeatTrack):(true|false)"))return "native.options.write";
        if(command.matches("queueAdd:spotify:track:[A-Za-z0-9]{22}"))return "native.queue.add";
        if(NativeQueueEdit.validCommand(command))return "native.queue.edit";
        if(PlaylistAppend.validCommand(command))return "playlist.add";
        if(PlaylistEdit.parse(command)!=null)return "playlist.edit";
        if(PlaylistCreate.name(command)!=null)return "playlist.create";
        return null;
    }
    static NativeWriteRequest build(String command){
        String scope=scope(command);
        if(scope==null||"native.queue.edit".equals(scope)||"playlist.add".equals(scope)||"playlist.edit".equals(scope)||"playlist.create".equals(scope))throw new IllegalArgumentException("Unsupported request without fresh queue");
        Wire.Writer body=new Wire.Writer(),options=new Wire.Writer();
        // CommandOptions.only_for_local_device. Never set override_restrictions.
        options.bool(2,true);
        if("native.queue.add".equals(scope)){
            Wire.Writer track=new Wire.Writer();track.string(1,command.substring("queueAdd:".length()));
            body.message(1,track);body.message(2,options);
            return new NativeWriteRequest("AddToQueue",body.toByteArray());
        }
        int field=command.startsWith("shuffle:")?3:command.startsWith("repeatContext:")?2:1;
        Wire.Writer optional=new Wire.Writer();optional.bool(1,command.endsWith(":true"));
        body.message(field,optional);body.message(4,options);
        return new NativeWriteRequest("SetOptions",body.toByteArray());
    }
}
