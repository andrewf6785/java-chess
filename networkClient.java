import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class networkClient implements WebSocket.Listener {
    HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(90)).build();
    volatile WebSocket socket;
    volatile boolean white;
    volatile boolean started;
    volatile boolean rematch;
    volatile long lastMessage = System.nanoTime();
    volatile int appliedPly;
    volatile String ending;
    int endingPly;
    boolean ended;
    StringBuilder message = new StringBuilder();
    BlockingQueue<String> starts = new LinkedBlockingQueue<String>();
    BlockingQueue<String> acknowledgements = new LinkedBlockingQueue<String>();
    BlockingQueue<String[]> moves = new LinkedBlockingQueue<String[]>();
    BlockingQueue<String> finished = new LinkedBlockingQueue<String>();
    CompletableFuture<Void> outgoing = CompletableFuture.completedFuture(null);
    CompletableFuture<WebSocket> connection;
    ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r,"chess-heartbeat");
        thread.setDaemon(true);
        return thread;
    });

    networkClient(String address){
        URI uri = URI.create(address.replaceFirst("^https:","wss:").replaceFirst("^http:","ws:"));
        if(!"ws".equals(uri.getScheme()) && !"wss".equals(uri.getScheme()))throw new IllegalArgumentException("Use an https:// or wss:// server URL.");
        if(uri.getPath().isEmpty() || uri.getPath().equals("/"))uri=URI.create(uri.getScheme()+"://"+uri.getRawAuthority()+"/play");
        connection = client.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(90)).buildAsync(uri,this);
        connection.whenComplete((connected,error) -> {
            if(error!=null)end("Could not connect to the server. Game ended.",appliedPly);
            else if(ending!=null)connected.abort();
        });
        heartbeat.scheduleAtFixedRate(() -> {
            WebSocket connected = socket;
            if(connected==null || ending!=null)return;
            if(System.nanoTime()-lastMessage>TimeUnit.SECONDS.toNanos(25)){
                end("Connection to server lost. Game ended.",appliedPly);
                connected.abort();
            }
            else connected.sendPing(ByteBuffer.wrap(new byte[]{1})).exceptionally(error -> {
                end("Connection to server lost. Game ended.",appliedPly);
                return null;
            });
        },5,5,TimeUnit.SECONDS);
    }

    public boolean waitForMatch() throws InterruptedException {
        return starts.take().equals("START");
    }

    public void onOpen(WebSocket connected){
        socket=connected;
        lastMessage=System.nanoTime();
        connected.request(1);
    }

    public CompletionStage<?> onText(WebSocket connected, CharSequence text, boolean last){
        lastMessage=System.nanoTime();
        message.append(text);
        if(last){
            String received = message.toString();
            message.setLength(0);
            String[] fields = received.split(" ");
            if(fields[0].equals("WAIT"))boardDisplay.showMessage("Waiting for another player...");
            else if(fields[0].equals("START")){
                white=fields[1].equals("WHITE");
                started=true;
                starts.offer("START");
            }
            else if(fields[0].equals("OK"))acknowledgements.offer(received);
            else if(fields[0].equals("MOVE"))moves.offer(fields);
            else if(fields[0].equals("END")){
                rematch=(fields[2].equals("resigned") || fields[2].equals("disconnected"))
                    && fields[1].equals(white ? "WHITE" : "BLACK");
                end(result(fields[1],fields[2]),Integer.parseInt(fields[3]));
            }
            else if(fields[0].equals("ERROR")){
                write("DESYNC");
                end("Server rejected a move. Game ended.",appliedPly);
            }
        }
        connected.request(1);
        return null;
    }

    public CompletionStage<?> onPing(WebSocket connected, ByteBuffer data){
        lastMessage=System.nanoTime();
        connected.request(1); // Java automatically replies with pong
        return null;
    }

    public CompletionStage<?> onPong(WebSocket connected, ByteBuffer data){
        lastMessage=System.nanoTime();
        connected.request(1);
        return null;
    }

    public CompletionStage<?> onClose(WebSocket connected, int status, String reason){
        end("Connection to server lost. Game ended.",appliedPly);
        return null;
    }

    public void onError(WebSocket connected, Throwable error){
        end("Connection to server lost. Game ended.",appliedPly);
    }

    synchronized CompletableFuture<Void> write(String text){
        outgoing=outgoing.thenCompose(ignored -> socket.sendText(text,true)).thenApply(ignored -> null);
        outgoing.exceptionally(error -> {
            end("Connection to server lost. Game ended.",appliedPly);
            return null;
        });
        return outgoing;
    }

    public boolean sendMove(int ply, String from, String to, String promotion) throws InterruptedException {
        write("MOVE "+ply+" "+from+" "+to+" "+promotion);
        return acknowledgements.take().equals("OK "+ply);
    }

    public String[] nextMove(board b) throws InterruptedException {
        String[] move = moves.take();
        if(move.length==0)return null;
        position from = b.convertPosition(move[2].charAt(0),move[2].charAt(1)-'0');
        position to = b.convertPosition(move[3].charAt(0),move[3].charAt(1)-'0');
        piece moving = b.whatOccupies(from);
        boolean promotion = moving.identifier==1 && (to.y==0 || to.y==7);
        if(Integer.parseInt(move[1])!=b.round || moving.identifier==0 || moving.getColor()!=(b.round%2==0)
            || !b.move(to,moving) || promotion==move[4].equals("-")){
            write("DESYNC");
            end("The boards disagreed on a move. Game ended.",appliedPly);
            return null;
        }
        return new String[]{move[2],move[3],move[4]};
    }

    public synchronized void applied(int ply){
        appliedPly=ply;
        finishIfApplied();
    }

    synchronized void end(String reason, int ply){
        if(ending!=null)return;
        ending=reason;
        endingPly=ply;
        finishIfApplied();
    }

    void finishIfApplied(){
        // Apply any accepted last move before displaying the ending and statistics.
        if(!ended && ending!=null && appliedPly>=endingPly){
            ended=true;
            boardDisplay.endGame(ending);
            starts.offer("END");
            acknowledgements.offer("END");
            moves.offer(new String[0]);
            finished.offer(ending);
        }
    }

    String result(String winner, String reason){
        String player = winner.equals("WHITE") ? "Player 1 (White)" : "Player 2 (Black)";
        if(reason.equals("resigned"))return player+" wins by resignation!";
        if(reason.equals("disconnected"))return player+" wins: the opponent disconnected.";
        if(reason.equals("checkmate"))return player+" wins by checkmate!";
        if(reason.equals("stalemate"))return "Draw by stalemate!";
        if(reason.equals("cancelled"))return "Matchmaking cancelled.";
        if(reason.equals("server_shutdown"))return "Server shut down. Game ended without a winner.";
        return "The boards disagreed on a move. Game ended without a winner.";
    }

    public void resign(){
        if(socket==null){
            end("Matchmaking cancelled.",appliedPly);
            connection.cancel(true);
        }
        else write("RESIGN");
    }

    public void finishGame(String reason) throws InterruptedException {
        write("FINISH "+reason);
        finished.take();
    }

    public void disconnect(){
        rematch=false;
        end("Disconnected from server.",appliedPly);
        if(socket==null)connection.cancel(true);
        close();
    }

    public void close(){
        heartbeat.shutdownNow();
        if(socket!=null)socket.sendClose(WebSocket.NORMAL_CLOSURE,"Game ended");
        client.shutdown();
    }
}
