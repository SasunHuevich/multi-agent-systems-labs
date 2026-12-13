import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.SimpleBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.util.Logger;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class Task1zhElectionBehaviour extends SimpleBehaviour {
    private static final String ELECTION_PROTOCOL = "coordinator-election";
    private static final long VOTE_WINDOW_MS = 1000;

    private final int expectedCandidates;
    private final String electionId;
    private final Set<String> candidates = new HashSet<>();
    private final Logger logger;
    private final long discoveryDeadline;

    private boolean started = false;
    private boolean finished = false;
    private long voteDeadline;

    public Task1zhElectionBehaviour(Agent agent, int expectedCandidates, String electionId) {
        super(agent);
        this.expectedCandidates = expectedCandidates;
        this.electionId = electionId;
        this.logger = Logger.getMyLogger(agent.getLocalName());
        this.discoveryDeadline = System.currentTimeMillis() + 3000;
    }

    @Override
    public void action() {
        if (!started) {
            if (!discoverCandidates()) {
                block(200);
                return;
            }

            started = true;
            logger.log(Logger.INFO, "Агент " + myAgent.getLocalName()
                    + " начал выборы координатора. Кандидаты: " + candidates);

            for (String candidate : candidates) {
                if (!candidate.equals(myAgent.getLocalName())) {
                    sendElectionMessage(candidate);
                }
            }

            voteDeadline = System.currentTimeMillis() + VOTE_WINDOW_MS;
        }

        MessageTemplate template = MessageTemplate.and(
                MessageTemplate.MatchProtocol(ELECTION_PROTOCOL),
                MessageTemplate.MatchConversationId(electionId));

        ACLMessage msg = myAgent.receive(template);
        while (msg != null) {
            String candidate = msg.getContent();
            if (candidate != null) {
                candidate = candidate.trim();
                if (!candidate.isEmpty()) {
                    candidates.add(candidate);
                }
            }
            msg = myAgent.receive(template);
        }

        if (System.currentTimeMillis() < voteDeadline) {
            block(100);
            return;
        }

        String winner = Collections.min(candidates);
        logger.log(Logger.INFO, "Агент " + myAgent.getLocalName()
                + " завершил выборы. Победитель: " + winner);

        if (winner.equals(myAgent.getLocalName())) {
            ((Task1zhCalculatorAgent) myAgent).becomeCoordinator();
        } else {
            logger.log(Logger.INFO, "Агент " + myAgent.getLocalName()
                    + " остается вычислителем. Координатор: " + winner);
        }

        finished = true;
    }

    private boolean discoverCandidates() {
        candidates.clear();
        candidates.add(myAgent.getLocalName());

        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-calculator");
        template.addServices(sd);

        try {
            DFAgentDescription[] result = DFService.search(myAgent, template);
            for (DFAgentDescription dfd : result) {
                candidates.add(dfd.getName().getLocalName());
            }
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Ошибка поиска вычислителей в DF: " + e.getMessage());
        }

        if (candidates.size() < expectedCandidates
                && System.currentTimeMillis() < discoveryDeadline) {
            logger.log(Logger.INFO, "Агент " + myAgent.getLocalName()
                    + " ждет регистрации всех вычислителей: найдено "
                    + candidates.size() + " из " + expectedCandidates);
            return false;
        }

        return true;
    }

    private void sendElectionMessage(String candidate) {
        ACLMessage msg = new ACLMessage(ACLMessage.INFORM);
        msg.addReceiver(new AID(candidate, AID.ISLOCALNAME));
        msg.setProtocol(ELECTION_PROTOCOL);
        msg.setConversationId(electionId);
        msg.setContent(myAgent.getLocalName());
        myAgent.send(msg);
    }

    @Override
    public boolean done() {
        return finished;
    }
}
