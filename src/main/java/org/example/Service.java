package org.example;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class Service {

    Map<Item, Integer> votes = new HashMap<>();

    List<MainView> viewList = new ArrayList<>();

    public synchronized void vote(Item item, int voteChange) {
        int currentVotes = this.votes.getOrDefault(item, 0);
        currentVotes = currentVotes + voteChange;
        votes.put(item, currentVotes);
        VotesChanged votesChanged = new VotesChanged(item, currentVotes);
        viewList.forEach(v -> v.votesChanged(votesChanged));
    }

    public synchronized Map<Item, Integer> getVotes() {
        return new HashMap<>(votes);
    }

    public synchronized void regiseterView(MainView mainView) {
        viewList.add(mainView);
    }

    public synchronized void deregister(MainView mainView) {
        viewList.remove(mainView);
    }
}
