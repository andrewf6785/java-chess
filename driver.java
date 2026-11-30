public class driver {
    public static void main(String[] args) throws InterruptedException {
        // initialize board
        board b = new board();
        b.initializeBoard();
        b.print();

        String server = null;
        for(int i=0; i<args.length; i++){
            if(args[i].equals("--ascii"))continue;
            if(args[i].equals("--online") && i+1<args.length)server=args[++i];
            else {
                boardDisplay.finish("Usage: java driver [--ascii] [--online SERVER_URL]");
                return;
            }
        }
        while(true){
        if(server==null)boardDisplay.setResignAction(() -> boardDisplay.endGame("Player "+(boardDisplay.display.round%2==0 ? 2 : 1)+" wins by resignation!"));
        networkClient network = null;
        if(server!=null){
            boardDisplay.showWaiting(true);
            boardDisplay.waitForOpponent("Connecting to the server...");
            try {
                network = new networkClient(server);
                networkClient online = network;
                boardDisplay.setResignAction(() -> {
                    if(boardDisplay.display.waiting){
                        online.disconnect();
                        boardDisplay.window.dispose();
                    }
                    else online.resign();
                });
                if(online.waitForMatch()){
                    boardDisplay.setPlayerView(online.white);
                    boardDisplay.showWaiting(false);
                    boardDisplay.showMessage("You are "+(online.white ? "White" : "Black")+".");
                }
            }
            catch(IllegalArgumentException error){
                boardDisplay.endGame("Could not connect: use a valid server URL.");
            }
        }
        // main game loop
        while(boardDisplay.endReason==null && !b.gameOver()){
            // for(int row =0, column =0; row<8; row++){
            // column =0;
            // while(column<8){
            //     System.out.print((b.board[row][column].getColor()) ? "White " : "Black ");
            //     System.out.println(b.board[row][column].getClass().toString()+" "+b.board[row][column].getPossibleMoves(b)); //testing
            //     column++;
            // }
            // }

            

            b.print();

            boolean localMove = network==null || network.white==(b.round%2==0);
            String[] remoteMove = null;
            if(!localMove){
                boardDisplay.waitForOpponent("You are "+(network.white ? "White" : "Black")+". Waiting for your opponent...");
                remoteMove=network.nextMove(b);
                if(remoteMove==null)break;
            }


            position movingPiece = new position();
            String prompt = "Piece to move (example, a1): ";
            if(network!=null)prompt="You are "+(network.white ? "White" : "Black")+". "+prompt;
            if(b.spotInDanger(b.findKing(b.round%2==0),b.round%2!=0)){
                prompt="Your king is in check! "+prompt;
            }


            String in = localMove ? boardDisplay.readInput(prompt) : remoteMove[0];
            if(in==null || boardDisplay.endReason!=null)break;
            if(in.length()!=2 || in.charAt(0)<'a' || in.charAt(0)>'h' || in.charAt(1)<'1' || in.charAt(1)>'8'){
                boardDisplay.showMessage("Enter a square from a1 to h8!");
                continue;
            }
            movingPiece = b.convertPosition(in.charAt(0), Integer.parseInt(in.substring(1)));



            //if you are trying to move an empty space or the wrong color piece
            if(b.whatOccupies(movingPiece).identifier==0 || (b.round%2==0 ? !b.whatOccupies(movingPiece).getColor() : b.whatOccupies(movingPiece).getColor())){
                boardDisplay.showMessage("You can't select that piece!");
                continue;
            }

            // enjoy this java slop print statement
            boardDisplay.showMessage("Moving "+b.whatOccupies(movingPiece).toString().substring(0,b.whatOccupies(movingPiece).toString().indexOf('@')));


            String in2 = localMove ? boardDisplay.readInput("Where to move piece: ") : remoteMove[1];
            if(in2==null || boardDisplay.endReason!=null)break;
            if(in2.length()!=2 || in2.charAt(0)<'a' || in2.charAt(0)>'h' || in2.charAt(1)<'1' || in2.charAt(1)>'8'){
                boardDisplay.showMessage("Enter a square from a1 to h8!");
                continue;
            }
            position locationToMove = b.convertPosition(in2.charAt(0), Integer.parseInt(in2.substring(1)));
            //System.out.println("Moving "+b.whatOccupies(locationToMove));
            if(locationToMove.equals(movingPiece)){
                boardDisplay.showMessage("You can't select that space! You're already there bro.");
                continue;
            }
            if(b.whatOccupies(locationToMove).identifier>0 && b.whatOccupies(movingPiece).getColor() == b.whatOccupies(locationToMove).getColor()){ //can't take own piece
                boardDisplay.showMessage("You can't select that space! A piece of your color is there already.");
                continue;
            }   
            if(b.move(locationToMove,b.whatOccupies(movingPiece))){ //if move is possible / nothing is in the way
                piece moving = b.whatOccupies(movingPiece);
                String promotion = "-";
                if(moving.identifier==1 && (locationToMove.y==0 || locationToMove.y==7)){
                    promotion = localMove ? boardDisplay.readInput("Promote pawn to queen, rook, bishop, or knight: ") : remoteMove[2];
                    if(promotion==null)break;
                    while(!promotion.equals("queen") && !promotion.equals("rook") && !promotion.equals("bishop") && !promotion.equals("knight")){
                        promotion = boardDisplay.readInput("Choose queen, rook, bishop, or knight: ");
                        if(promotion==null)break;
                    }
                }
                if(boardDisplay.endReason!=null)break;
                if(network!=null && localMove && !network.sendMove(b.round,in,in2,promotion))break;
                position takenPosition = new position(locationToMove);
                if(moving.identifier==1 && movingPiece.x!=locationToMove.x && b.whatOccupies(locationToMove).identifier==0){
                    takenPosition = new position(movingPiece.y,locationToMove.x); // en passant takes the adjacent pawn
                }
                if(b.round%2==0){
                    b.player1.taken.add(b.removePiece(takenPosition)); //add piece identifier to player taken list for stats
                    b.whatOccupies(movingPiece).setPosition(new position(locationToMove)); //update piece position data
                    b.placePiece(b.whatOccupies(movingPiece), locationToMove); // place piece in new location on board
                    b.removePiece(movingPiece); //remove old piece

                    b.whatOccupies(locationToMove).hasMoved=true;
                }
                else {
                    b.player2.taken.add(b.removePiece(takenPosition));
                    b.whatOccupies(movingPiece).setPosition(new position(locationToMove));
                    b.placePiece(b.whatOccupies(movingPiece), locationToMove);
                    b.removePiece(movingPiece);

                    b.whatOccupies(locationToMove).hasMoved=true;
                }

                if(moving.identifier==6 && Math.abs(locationToMove.x-movingPiece.x)==2){
                    position rookPosition = new position(movingPiece.y,locationToMove.x>movingPiece.x ? 7 : 0);
                    position rookNewPosition = new position(movingPiece.y,locationToMove.x>movingPiece.x ? locationToMove.x-1 : locationToMove.x+1);
                    piece castlingRook = b.whatOccupies(rookPosition);
                    castlingRook.setPosition(rookNewPosition);
                    b.placePiece(castlingRook,rookNewPosition);
                    b.removePiece(rookPosition);
                    castlingRook.hasMoved=true;
                }

                b.enPassantPawn = null;
                if(moving.identifier==1 && Math.abs(locationToMove.y-movingPiece.y)==2)b.enPassantPawn=moving;

                if(moving.identifier==1 && (locationToMove.y==0 || locationToMove.y==7)){
                    piece promotedPiece;
                    if(promotion.equals("queen"))promotedPiece = new queen(locationToMove.y,locationToMove.x);
                    else if(promotion.equals("rook"))promotedPiece = new rook(locationToMove.y,locationToMove.x);
                    else if(promotion.equals("bishop"))promotedPiece = new bishop(locationToMove.y,locationToMove.x);
                    else promotedPiece = new knight(locationToMove.y,locationToMove.x);
                    promotedPiece.setColor(moving.getColor());
                    promotedPiece.hasMoved=true;
                    b.placePiece(promotedPiece,locationToMove);
                }
            }
            else{
                boardDisplay.showMessage("You can't select that space ; the move is not possible or leaves your king in check!");
                continue;
            }

            boardDisplay.showMessage(in+" to "+in2);
            b.round++;
            if(network!=null)network.applied(b.round);
            b.switchEmptySpacesColor();


            //System.out.println("Kings available moves: "+b.kings.get(0).getPossibleMoves(b));

            //continue;
        }
        if(network!=null && boardDisplay.endReason==null)network.finishGame(b.checkmate(b.round%2==0) ? "CHECKMATE" : "STALEMATE");
        String result = "GAME OVER\n";
        b.print();
        if(boardDisplay.endReason!=null)result+=boardDisplay.endReason;
        else if(b.checkmate(b.round%2==0))result+="Player "+(b.round%2==0 ? 2 : 1)+" wins by checkmate!";
        else result+="Draw by stalemate!";
        result+="\n\nPlayer stats: \n";
        result+="Player 1 (White): \n";
        result+=b.player1.printStats()+"\n\n";
        result+="Player 2 (Black): \n";
        result+=b.player2.printStats()+"\n";
        result+="Moves played: "+b.round;
        boardDisplay.showWaiting(network!=null && network.rematch);
        boardDisplay.finish(result);
        if(network!=null)network.close();
        if(network==null || !network.rematch)break;
        boardDisplay.reset();
        b = new board();
        b.initializeBoard();
        b.print();
        }
    }

}
