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

public class Task1zElectionBehaviour extends SimpleBehaviour {
    private static final String ELECTION_PROTOCOL = "coordinator-election";
    private static final long VOTE_WINDOW_MS = 1000;

    private final String electionId;
    private final Set<String> candidates = new HashSet<>();
    private final Logger logger;

    private boolean started = false;
    private boolean finished = false;
    private long voteDeadline;

    public Task1zElectionBehaviour(Agent agent, String electionId) {
        super(agent);
        this.electionId = electionId;
        this.logger = Logger.getMyLogger(agent.getLocalName());
    }

    @Override
    public void action() {
        if (!started) {
            started = true;
            discoverCandidates();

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

        // Пока шли выборы, кто-то мог уже стать координатором.
        // Тогда второй координатор не нужен.
        if (((Task1zCalculatorAgent) myAgent).coordinatorExists()) {
            logger.log(Logger.INFO, "Агент " + myAgent.getLocalName()
                    + " видит, что координатор уже выбран. Выборы отменены.");
            finishElection();
            return;
        }

        // Оставляем только тех кандидатов, кто реально ещё зарегистрирован
        // как вычислитель. Это отсекает имена убитого координатора и старые сообщения.
        Set<String> alive = searchCurrentCalculators();
        alive.add(myAgent.getLocalName());
        candidates.retainAll(alive);
        candidates.add(myAgent.getLocalName());

        String winner = Collections.min(candidates);
        logger.log(Logger.INFO, "Агент " + myAgent.getLocalName()
                + " завершил выборы. Победитель: " + winner);

        if (winner.equals(myAgent.getLocalName())) {
            ((Task1zCalculatorAgent) myAgent).becomeCoordinator();
        } else {
            logger.log(Logger.INFO, "Агент " + myAgent.getLocalName()
                    + " остается вычислителем. Координатор: " + winner);
        }

        finishElection();
    }

    private void discoverCandidates() {
        candidates.clear();
        candidates.add(myAgent.getLocalName());
        candidates.addAll(searchCurrentCalculators());
    }

    private Set<String> searchCurrentCalculators() {
        Set<String> result = new HashSet<>();

        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-calculator");
        template.addServices(sd);

        try {
            DFAgentDescription[] found = DFService.search(myAgent, template);
            for (DFAgentDescription dfd : found) {
                result.add(dfd.getName().getLocalName());
            }
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Ошибка поиска вычислителей в DF: " + e.getMessage());
        }

        return result;
    }

    private void sendElectionMessage(String candidate) {
        ACLMessage msg = new ACLMessage(ACLMessage.INFORM);
        msg.addReceiver(new AID(candidate, AID.ISLOCALNAME));
        msg.setProtocol(ELECTION_PROTOCOL);
        msg.setConversationId(electionId);
        msg.setContent(myAgent.getLocalName());
        myAgent.send(msg);
    }

    private void finishElection() {
        ((Task1zCalculatorAgent) myAgent).electionFinished();
        finished = true;
    }

    @Override
    public boolean done() {
        return finished;
    }
}
