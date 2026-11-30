import java.util.List;
import java.util.ArrayList;

public class player {
    List<Integer> taken = new ArrayList<Integer>();

    public String printStats(){
        String stats = "";
        String[] names = {"Empty spaces", "Pawns", "Knights", "Bishops", "Rooks", "Queens"};
        int[] counts = new int[6];
        for(int id : taken){
            counts[id]++;
        }
        int piecesTaken = 0;
        for(int i=1; i<counts.length; i++){
            stats+=names[i]+": "+counts[i]+"\n";
            piecesTaken+=counts[i];
        }
        stats+="Total pieces taken: "+piecesTaken+"\n";
        stats+="Moves without a capture: "+counts[0];
        return stats;
    }
}
