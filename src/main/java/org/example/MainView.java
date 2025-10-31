package org.example;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;

import java.util.HashMap;
import java.util.Map;

@Route
public class MainView extends VerticalLayout {
    private final Service service;
    private Map<Item,ItemRow> itemRowMap = new HashMap<>();
    private UI ui;

    public MainView(Service service) {
        this.service = service;

        add(new H1("Voting"));

        Map<Item, Integer> votes = service.getVotes();
        for(Item i : Item.values()) {
            ItemRow row = new ItemRow(i);
            row.setVotes(votes.getOrDefault(i,0));
            add(row);
            itemRowMap.put(i, row);
        }

    }

    public void votesChanged(VotesChanged votesChanged) {
        ui.access(() -> {
            itemRowMap.get(votesChanged.item()).setVotes(votesChanged.currentVotes());
        });
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        this.ui = attachEvent.getUI();
        service.regiseterView(this);
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        service.deregister(this);
        super.onDetach(detachEvent);
    }

    class ItemRow extends HorizontalLayout {
        private Span votes = new Span();
        private Button voteUp = new Button("👍");
        private Button voteDown = new Button("👎");
        public ItemRow(Item item) {
            add(item.name());
            add(voteUp);
            add(voteDown);
            add(votes);
            voteUp.addClickListener(e -> service.vote(item, 1));
            voteDown.addClickListener(e-> service.vote(item, -1));
            setAlignItems(Alignment.BASELINE);
        }

        public void setVotes(Integer votes) {
            this.votes.setText(votes + " votes");
        }
    }

}
