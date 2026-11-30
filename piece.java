import java.util.List;
import java.util.ArrayList;


public abstract class piece {
    private boolean color; // white == true;
    // identifier of piece
    int identifier;
    // position of piece
    position p = new position();

    boolean hasMoved = false;

    public boolean getColor(){
        return color;
    }

    public void setColor(boolean color){
        this.color = color;
    }

    public void setIdentifier(int id){
        identifier = id;
    }

    public void setPosition(position newPosition){
        p = newPosition;
    }

    public position getPosition(){
        return p;
    }


    public abstract List<position> getPossibleMoves(board b);



    // // returns if a move is possible 
    // public boolean move(position newPosition){
    //     // cannot move to current position
    //     if(newPosition.equals(p)){
    //         System.out.println("new position == old position");
    //         return false;
    //     }
    //     boolean possible = false;
    //     for(position possibleMove : getPossibleMoves()){
    //         if(possibleMove.equals(newPosition))return possible=true;
    //     }
    //     return possible;
    // }


    // i stole this override from google
    @Override 
    public boolean equals(Object obj){
        if (this == obj) {
            return true;
        }
        // 2. Check for null and verify exact class match
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        // 3. Cast the Object to your specific class
        piece other = (piece) obj;
        // 4. Compare significant fields (use == for primitives, Objects.equals for objects)
        return this.color == other.color && this.identifier==other.identifier && this.getPosition().equals(other.getPosition());
    }
}



class emptySpace extends piece {
    

    emptySpace(int yPosition, int xPosition){
        setIdentifier(0);
        setColor(false);
    }

    emptySpace(){
        setIdentifier(0);
        setColor(false);
    }

    public List<position> getPossibleMoves(board b){
    List<position> possibleMoves = new ArrayList<position>(); 
    return possibleMoves;
    }
}

// unique pieces 

class king extends piece {
    king(int yPosition, int xPosition){
        setIdentifier(6);

        p.setPosition(yPosition, xPosition);
    }

    king(position newPosition){
        setPosition(newPosition);
    }
    
    
    public List<position> getPossibleMoves(board b){
        List<position> firstPass = new ArrayList<position>();

        // the king has 8 possible moves if he is absolutely free
        // left and right:
        if(p.x-1>=0){firstPass.add(new position(p.y,p.x-1));} // left is not out of bounds
        if(p.x+1<=7){firstPass.add(new position(p.y,p.x+1));} // right is not out of bounds
        // 4 diaganols 
        if(p.x-1>=0 && p.y+1<=7){firstPass.add(new position(p.y+1,p.x-1));} // up & left good
        if(p.x-1>=0 && p.y-1>=0){firstPass.add(new position(p.y-1,p.x-1));} // down & left good
        if(p.x+1<=7 && p.y+1<=7){firstPass.add(new position(p.y+1,p.x+1));} // up and right good
        if(p.x+1<=7 && p.y-1>=0){firstPass.add(new position(p.y-1,p.x+1));} // down and right good
        //up and down
        if(p.y-1>=0){firstPass.add(new position(p.y-1,p.x));} // down is good
        if(p.y+1<=7){firstPass.add(new position(p.y+1,p.x));} // up is good

        // castling
        if(!hasMoved && p.x==4 && p.y==(getColor() ? 7 : 0) && !b.spotInDanger(p,!getColor())){
            piece kingSideRook = b.whatOccupies(new position(p.y,7));
            if(kingSideRook.identifier==4 && kingSideRook.getColor()==getColor() && !kingSideRook.hasMoved
                && b.whatOccupies(new position(p.y,5)).identifier==0 && b.whatOccupies(new position(p.y,6)).identifier==0
                && !b.spotInDanger(new position(p.y,5),!getColor()) && !b.spotInDanger(new position(p.y,6),!getColor())){
                firstPass.add(new position(p.y,6));
            }
            piece queenSideRook = b.whatOccupies(new position(p.y,0));
            if(queenSideRook.identifier==4 && queenSideRook.getColor()==getColor() && !queenSideRook.hasMoved
                && b.whatOccupies(new position(p.y,1)).identifier==0 && b.whatOccupies(new position(p.y,2)).identifier==0 && b.whatOccupies(new position(p.y,3)).identifier==0
                && !b.spotInDanger(new position(p.y,3),!getColor()) && !b.spotInDanger(new position(p.y,2),!getColor())){
                firstPass.add(new position(p.y,2));
            }
        }


        List<position> possibleMoves = new ArrayList<position>();        
        for(position posMove : firstPass){
            if(b.whatOccupies(posMove).identifier>0 && b.whatOccupies(posMove).getColor()==getColor()){ //can't move onto own piece
                continue;
            }
            possibleMoves.add(posMove);

        }
        return possibleMoves;
    }
}

class queen extends piece {

    queen(int yPosition, int xPosition){
        p.setPosition(yPosition, xPosition);

        setIdentifier(5);
    }

    public List<position> getPossibleMoves(board b){
        List<position> firstPass = new ArrayList<position>();

        // queen combines everything together from the rook and the bishop
        // rook moves:
        // up
        for(int y1 = p.y+1; y1<8; y1++){
            if(b.whatOccupies(new position(y1,p.x)).identifier>0 && b.whatOccupies(new position(y1,p.x)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,p.x)).identifier>0){firstPass.add(new position(y1,p.x));break;}//piece of opposite color blocking the way
            firstPass.add(new position(y1,p.x));
        }
        // down
        for(int y1 = p.y-1; y1>=0; y1--){
            if(b.whatOccupies(new position(y1,p.x)).identifier>0 && b.whatOccupies(new position(y1,p.x)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,p.x)).identifier>0){firstPass.add(new position(y1,p.x));break;}
            firstPass.add(new position(y1,p.x));
        }
        // left
        for(int x1 = p.x-1; x1>=0; x1--){
            if(b.whatOccupies(new position(p.y,x1)).identifier>0 && b.whatOccupies(new position(p.y,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(p.y,x1)).identifier>0){firstPass.add(new position(p.y,x1));break;}
            firstPass.add(new position(p.y,x1));
        }
        // right
        for(int x1 = p.x+1; x1<=7; x1++){
            if(b.whatOccupies(new position(p.y,x1)).identifier>0 && b.whatOccupies(new position(p.y,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(p.y,x1)).identifier>0){firstPass.add(new position(p.y,x1));break;}
            firstPass.add(new position(p.y,x1));
        }
        // bishop moves:
        // up and right diaganol
        for(int x1 = p.x+1, y1 = p.y+1; x1<8 && y1<8; x1++, y1++){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }
        // down and right diaganol
        for(int x1 = p.x+1, y1 = p.y-1; x1<8 && y1>=0; x1++, y1--){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }
        // up and left diaganol
        for(int x1 = p.x-1, y1 = p.y+1; x1>=0 && y1<8; x1--, y1++){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }
        // down and left diaganol
        for(int x1 = p.x-1, y1 = p.y-1; x1>=0 && y1>=0; x1--, y1--){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }

        List<position> possibleMoves = new ArrayList<position>();
        for(position posMove : firstPass){
            if(b.whatOccupies(posMove).identifier>0 && b.whatOccupies(posMove).getColor()==getColor()){ //can't move onto own piece
                continue;
            }
            possibleMoves.add(posMove);

        }
        return possibleMoves;
    }
}


class rook extends piece {

    rook(int yPosition, int xPosition){
        p.setPosition(yPosition, xPosition);

        setIdentifier(4);
    }

    public List<position> getPossibleMoves(board b){
        List<position> firstPass = new ArrayList<position>();

        // rook can move in straight lines infinitely 
        // up
        for(int y1 = p.y+1; y1<8; y1++){
            if(b.whatOccupies(new position(y1,p.x)).identifier>0 && b.whatOccupies(new position(y1,p.x)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,p.x)).identifier>0){firstPass.add(new position(y1,p.x));break;}
            firstPass.add(new position(y1,p.x));
        }
        // down
        for(int y1 = p.y-1; y1>=0; y1--){
            if(b.whatOccupies(new position(y1,p.x)).identifier>0 && b.whatOccupies(new position(y1,p.x)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,p.x)).identifier>0){firstPass.add(new position(y1,p.x));break;}
            firstPass.add(new position(y1,p.x));
        }
        // left
        for(int x1 = p.x-1; x1>=0; x1--){
            if(b.whatOccupies(new position(p.y,x1)).identifier>0 && b.whatOccupies(new position(p.y,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(p.y,x1)).identifier>0){firstPass.add(new position(p.y,x1));break;}
            firstPass.add(new position(p.y,x1));
        }
        // right
        for(int x1 = p.x+1; x1<=7; x1++){
            if(b.whatOccupies(new position(p.y,x1)).identifier>0 && b.whatOccupies(new position(p.y,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(p.y,x1)).identifier>0){firstPass.add(new position(p.y,x1));break;}
            firstPass.add(new position(p.y,x1));
        }

        List<position> possibleMoves = new ArrayList<position>();
        for(position posMove : firstPass){
            if(b.whatOccupies(posMove).identifier>0 && b.whatOccupies(posMove).getColor()==getColor()){ //can't move onto own piece
                continue;
            }
            possibleMoves.add(posMove);

        }
        return possibleMoves;
    }

}

class bishop extends piece {

    bishop(int yPosition, int xPosition){
        p.setPosition(yPosition, xPosition);

        setIdentifier(3);
    }

    public List<position> getPossibleMoves(board b){
        List<position> firstPass = new ArrayList<position>();

        // bishop is a little more complicated: can move infinitely on the diaganols
        // up and right diaganol 
        for(int x1 = p.x+1, y1 = p.y+1; x1<8 && y1<8; x1++, y1++){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }
        // down and right diaganol
        for(int x1 = p.x+1, y1 = p.y-1; x1<8 && y1>=0; x1++, y1--){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }
        // up and left diaganol
        for(int x1 = p.x-1, y1 = p.y+1; x1>=0 && y1<8; x1--, y1++){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }
        // down and left diaganol
        for(int x1 = p.x-1, y1 = p.y-1; x1>=0 && y1>=0; x1--, y1--){
            if(b.whatOccupies(new position(y1,x1)).identifier>0 && b.whatOccupies(new position(y1,x1)).getColor()==getColor())break;
            if(b.whatOccupies(new position(y1,x1)).identifier>0){firstPass.add(new position(y1,x1));break;}
            firstPass.add(new position(y1,x1));
        }


        List<position> possibleMoves = new ArrayList<position>();
        for(position posMove : firstPass){
            if(b.whatOccupies(posMove).identifier>0 && b.whatOccupies(posMove).getColor()==getColor()){ //can't move onto own piece
                continue;
            }
            possibleMoves.add(posMove);

        }
        return possibleMoves;
    }

}

class knight extends piece {

    knight(int yPosition, int xPosition){
        p.setPosition(yPosition, xPosition);

        setIdentifier(2);
    }

    public List<position> getPossibleMoves(board b){
        List<position> firstPass = new ArrayList<position>();

        // knight has 8 possible moves
        if(p.x-1 >=0 && p.y+2<=7){firstPass.add(new position(p.y+2,p.x-1));} //up and to the left good
        if(p.x-1 >=0 && p.y-2>=0){firstPass.add(new position(p.y-2,p.x-1));} //down and to the left good
        if(p.x+1 <=7 && p.y+2<=7){firstPass.add(new position(p.y+2,p.x+1));} //up and to the right good
        if(p.x+1 <=7 && p.y-2>=0){firstPass.add(new position(p.y-2,p.x+1));} //down and to the right good
        if(p.x-2 >=0 && p.y+1<=7){firstPass.add(new position(p.y+1,p.x-2));}
        if(p.x-2 >=0 && p.y-1>=0){firstPass.add(new position(p.y-1,p.x-2));}
        if(p.x+2 <=7 && p.y+1<=7){firstPass.add(new position(p.y+1,p.x+2));}
        if(p.x+2 <=7 && p.y-1>=0){firstPass.add(new position(p.y-1,p.x+2));}

        List<position> possibleMoves = new ArrayList<position>();
        for(position posMove : firstPass){
            if(b.whatOccupies(posMove).identifier>0 && b.whatOccupies(posMove).getColor()==getColor()){ //can't move onto own piece
                continue;
            }
            possibleMoves.add(posMove);

        }
        return possibleMoves;
    }

}

class pawn extends piece {

    pawn(int yPosition, int xPosition){
        p.setPosition(yPosition, xPosition);
        
        setIdentifier(1);
    }

    public List<position> getPossibleMoves(board b){
        List<position> firstPass = new ArrayList<position>();

        //pawn can't actually move backwards tho, which means there's separate logic depending on the color
        if(getColor()){
            if(!hasMoved && p.y==6 && b.whatOccupies(new position(p.y-1,p.x)).identifier==0 && b.whatOccupies(new position(p.y-2,p.x)).identifier==0){firstPass.add(new position(p.y-2,p.x));}//pawns can move 2 forward if they haven't moved yet
            //pawns cannot take forward
            if(p.y-1>=0 && b.whatOccupies(new position(p.y-1,p.x)).identifier==0){firstPass.add(new position(p.y-1,p.x));} //forward is not out of bounds

            // pawns can also take diaganolly forward. But only taking. 
            if(p.y-1>=0 && p.x+1<=7 && b.whatOccupies(new position(p.y-1,p.x+1)).identifier>0 && !b.whatOccupies(new position(p.y-1,p.x+1)).getColor()){
                firstPass.add(new position(p.y-1,p.x+1));
            }
            if(p.y-1>=0 && p.x-1>=0 && b.whatOccupies(new position(p.y-1,p.x-1)).identifier>0 && !b.whatOccupies(new position(p.y-1,p.x-1)).getColor()){
                firstPass.add(new position(p.y-1,p.x-1));
            }


        }

        if(!getColor()){
            if(!hasMoved && p.y==1 && b.whatOccupies(new position(p.y+1,p.x)).identifier==0 && b.whatOccupies(new position(p.y+2,p.x)).identifier==0){firstPass.add(new position(p.y+2,p.x));}
            if(p.y+1<=7 && b.whatOccupies(new position(p.y+1,p.x)).identifier==0){firstPass.add(new position(p.y+1,p.x));} //forward is not out of bounds
            if(p.y+1<=7 && p.x+1<=7 && b.whatOccupies(new position(p.y+1,p.x+1)).identifier>0 && b.whatOccupies(new position(p.y+1,p.x+1)).getColor()){
                firstPass.add(new position(p.y+1,p.x+1));
            }
            if(p.y+1<=7 && p.x-1>=0 && b.whatOccupies(new position(p.y+1,p.x-1)).identifier>0 && b.whatOccupies(new position(p.y+1,p.x-1)).getColor()){
                firstPass.add(new position(p.y+1,p.x-1));
            }
        }

        // en passant is only available right after the other pawn moves 2 spaces
        if(b.enPassantPawn!=null && b.enPassantPawn.getColor()!=getColor()
            && b.enPassantPawn.p.y==p.y && Math.abs(b.enPassantPawn.p.x-p.x)==1){
            position enPassantPosition = new position(p.y+(getColor() ? -1 : 1),b.enPassantPawn.p.x);
            if(b.whatOccupies(enPassantPosition).identifier==0)firstPass.add(enPassantPosition);
        }
        
        
        List<position> possibleMoves = new ArrayList<position>();
        for(position posMove : firstPass){
            if(b.whatOccupies(posMove).identifier>0 && b.whatOccupies(posMove).getColor()==getColor()){ //can't move onto own piece
                continue;
            }
            possibleMoves.add(posMove);

        }
        return possibleMoves;
    }


}


//todo need to stop pieces from moving over other pieces unless it's juan [DONE]
//todo pawn taking logic [DONE]
//todo pieces cannot move through pieces of the opposite color either - need to take nearest piece first [DONE]
//todo pawns can move 2 spots if they haven't moved yet [DONE]
//todo pawns should not be able to take forwards like other pieces can [DONE]


//todo Better output each game round [DONE]

//TODO extensive error checking
//low priority:
//todo king should be able to castle [DONE]
//todo en passant? [DONE]
