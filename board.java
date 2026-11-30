//import java.util.List;
//import java.util.ArrayList;

public class board{
    piece [][] board = new piece[8][8];

    //set board to empty spaces
    board(){
        for(int row =0, column =0; row<8; row++){
                column =0;
                while(column<8){
                    board[row][column]=new emptySpace(row,column);
                    column++;
                }
            }
    }

    player player1 = new player();
    player player2 = new player();

    int round = 0;

    piece enPassantPawn = null;



    public void print(){
        boardDisplay.showBoard(this);
    }


    public piece whatOccupies(position somePosition){
        return board[somePosition.y][somePosition.x];
    }


    public int removePiece(position somePosition){
        int id = board[somePosition.y][somePosition.x].identifier;
        board[somePosition.y][somePosition.x]=new emptySpace(somePosition.y, somePosition.x);
        return id;
    }

    public void placePiece(piece somePiece, position somePosition){
        // let's assume the position is valid
        board[somePosition.y][somePosition.x]=somePiece;
    }

    public void switchEmptySpacesColor(){ //this is to preserve correct behavior and also bc I want a stat at the end for how many spaces players took
        for(int row =0, column =0; row<8; row++){
            column =0;
            while(column<8){
                if(board[row][column].identifier==0)board[row][column].setColor(round%2==0 ? false : true); // (oppo color of who's turn it is)
                column++;
            }
        }
    }

    // returns if a move is possible for some piece to make
    public boolean move(position newPosition, piece somePiece){
        // cannot move to current position
        if(newPosition.equals(somePiece.getPosition())){
            return false;
        }
        if(whatOccupies(newPosition).identifier==6)return false; // kings cannot be taken
        boolean possible = false;
        for(position possibleMove : somePiece.getPossibleMoves(this)){
            if(possibleMove.equals(newPosition))return kingSafeAfterMove(newPosition,somePiece);
        }
        return possible;
    }

    public boolean kingSafeAfterMove(position newPosition, piece somePiece){
        position oldPosition = somePiece.getPosition();
        piece takenPiece = whatOccupies(newPosition);
        piece takenPawn = null;
        position pawnPosition = new position(oldPosition.y,newPosition.x);

        if(somePiece.identifier==1 && oldPosition.x!=newPosition.x && takenPiece.identifier==0){
            takenPawn = whatOccupies(pawnPosition);
            removePiece(pawnPosition);
        }

        piece castlingRook = null;
        piece rookSpace = null;
        position rookPosition = new position(oldPosition.y,newPosition.x>oldPosition.x ? 7 : 0);
        position rookNewPosition = new position(oldPosition.y,newPosition.x>oldPosition.x ? newPosition.x-1 : newPosition.x+1);
        if(somePiece.identifier==6 && Math.abs(newPosition.x-oldPosition.x)==2){
            castlingRook = whatOccupies(rookPosition);
            rookSpace = whatOccupies(rookNewPosition);
            placePiece(castlingRook,rookNewPosition);
            removePiece(rookPosition);
            castlingRook.setPosition(rookNewPosition);
        }

        placePiece(somePiece,newPosition);
        removePiece(oldPosition);
        somePiece.setPosition(newPosition);
        boolean safe = !spotInDanger(findKing(somePiece.getColor()),!somePiece.getColor());

        placePiece(somePiece,oldPosition);
        placePiece(takenPiece,newPosition);
        somePiece.setPosition(oldPosition);
        if(takenPawn!=null)placePiece(takenPawn,pawnPosition);
        if(castlingRook!=null){
            placePiece(castlingRook,rookPosition);
            placePiece(rookSpace,rookNewPosition);
            castlingRook.setPosition(rookPosition);
        }
        return safe;
    }


    public position findKing(boolean colorValue){
        for(int row =0, column =0; row<8; row++){
            column =0;
            while(column<8){
                if(board[row][column].identifier==6 && board[row][column].getColor()==colorValue){
                    return board[row][column].p;
                }
                column++;
            }
        }
        return null;
    }

    public boolean spotInDanger(position somePosition, boolean colorValue){ //returns whether or not a specific spot is threatened by opponents
        //System.out.println(somePosition); //<--- testing
        for(int row =0, column =0; row<8; row++){
            column =0;
            while(column<8){
                if(board[row][column].identifier>0 && board[row][column].getColor()==colorValue){
                    if(board[row][column].identifier==1){
                        int direction = colorValue ? -1 : 1;
                        if(somePosition.y==row+direction && Math.abs(somePosition.x-column)==1)return true;
                    }
                    else if(board[row][column].identifier==6){
                        if(Math.max(Math.abs(somePosition.y-row),Math.abs(somePosition.x-column))==1)return true;
                    }
                    else {
                        for(position move : board[row][column].getPossibleMoves(this)){
                            //System.out.println(board[row][column].getPossibleMoves(this)); // <---- testing
                            if(move.equals(somePosition))return true;
                        }
                    }
                }
                column++;
            }
        }
        // System.out.print(colorValue ? "Black " : "White ");
        // System.out.println("king is not in danger");
        return false;
    }

    // checkmate means the king is in check and no piece can make a legal move

    public boolean checkmate(boolean colorValue){
        return spotInDanger(findKing(colorValue),!colorValue) && !hasLegalMove(colorValue);
    }

    public boolean hasLegalMove(boolean colorValue){
        for(int row =0, column =0; row<8; row++){
            column =0;
            while(column<8){
                if(board[row][column].identifier>0 && board[row][column].getColor()==colorValue){
                    for(position possibleMove : board[row][column].getPossibleMoves(this)){
                        if(move(possibleMove,board[row][column]))return true;
                    }
                }
                column++;
            }
        }
        return false;
    }

    public boolean gameOver(){ 
        return !hasLegalMove(round%2==0); // checkmate or stalemate for the player moving
    }


    public position convertPosition(char c, int y){
        position p = new position();
        switch(c){
            case 'a':
                p.x=0;
                break;
            case 'b':
                p.x=1;
                break;
            case 'c':
                p.x =2;
                break;
            case 'd':
                p.x=3;
                break;
            case 'e':
                p.x=4;
                break;
            case 'f':
                p.x=5;
                break;
            case 'g':
                p.x=6;
                break;
            case 'h':
                p.x=7;
                break;
        }
        p.y=8-y;
        return p;
    }

    // to start a clean game
    public void initializeBoard(){
        //place rooks 
        rook whiteRook1 = new rook(7,0);
        whiteRook1.setColor(true);
        rook whiteRook2 = new rook(7,7);
        whiteRook2.setColor(true);
        placePiece(whiteRook1,whiteRook1.getPosition());
        placePiece(whiteRook2,whiteRook2.getPosition());

        rook blackRook1 = new rook(0,0);
        blackRook1.setColor(false);
        rook blackRook2 = new rook(0,7);
        blackRook2.setColor(false);
        placePiece(blackRook1, blackRook1.getPosition());
        placePiece(blackRook2,blackRook2.getPosition());


        //place knights
        knight whiteKnight1 = new knight(7,1);
        whiteKnight1.setColor(true);
        knight whiteKnight2 = new knight(7, 6);
        whiteKnight2.setColor(true);
        placePiece(whiteKnight1,whiteKnight1.getPosition());
        placePiece(whiteKnight2,whiteKnight2.getPosition());
        
        knight blackKnight1 = new knight(0,1);
        blackKnight1.setColor(false);
        knight blackKnight2 = new knight(0, 6);
        blackKnight2.setColor(false);
        placePiece(blackKnight1,blackKnight1.getPosition());
        placePiece(blackKnight2,blackKnight2.getPosition());


        //place bishops
        bishop whiteBishop1 = new bishop(7,2);
        whiteBishop1.setColor(true);
        bishop whiteBishop2 = new bishop(7,5);
        whiteBishop2.setColor(true);
        placePiece(whiteBishop1,whiteBishop1.getPosition());
        placePiece(whiteBishop2,whiteBishop2.getPosition());

        bishop blackBishop1 = new bishop(0,2);
        blackBishop1.setColor(false);
        bishop blackBishop2 = new bishop(0,5);
        blackBishop2.setColor(false);
        placePiece(blackBishop1,blackBishop1.getPosition());
        placePiece(blackBishop2,blackBishop2.getPosition());


        //place queens
        queen whiteQueen1 = new queen(7,3);
        whiteQueen1.setColor(true);
        placePiece(whiteQueen1,whiteQueen1.getPosition());

        queen blackQueen1 = new queen(0,3);
        blackQueen1.setColor(false);
        placePiece(blackQueen1,blackQueen1.getPosition());


        //place kings
        king whiteKing1 = new king(7,4);
        whiteKing1.setColor(true);
        //kings.add(whiteKing1);
        placePiece(whiteKing1,whiteKing1.getPosition());

        king blackKing1 = new king(0,4);
        blackKing1.setColor(false);
        //kings.add(blackKing1);
        placePiece(blackKing1,blackKing1.getPosition());


        //place pawns
        for(int i=0;i<8;i++){
            pawn johnTheWhitePawn = new pawn(6,i);
            johnTheWhitePawn.setColor(true);
            placePiece(johnTheWhitePawn,johnTheWhitePawn.getPosition());
        }

        for(int i=0; i<8; i++){
            pawn billTheBlackPawn = new pawn(1,i);
            billTheBlackPawn.setColor(false);
            placePiece(billTheBlackPawn,billTheBlackPawn.getPosition());
        }
    }
}



