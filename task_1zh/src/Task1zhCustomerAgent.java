import jade.core.Agent;
import jade.core.AID;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.TickerBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.domain.FIPANames;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class Task1zhCustomerAgent extends Agent {
    private static final long REQUEST_INTERVAL_MS = 10000;

    private Logger logger;

    private int round = 0;
    private Round currentRound;

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Заказчик " + getLocalName()
                + " запущен. Координатор будет найден через DF.");

        addBehaviour(new TickerBehaviour(this, REQUEST_INTERVAL_MS) {
            protected void onTick() {
                startRound();
            }
        });

        addBehaviour(new MyBehaviour());
    }

    private void startRound() {
        AID coordinator = findCoordinator();
        if (coordinator == null) {
            logger.log(Logger.WARNING, "Заказчик " + getLocalName()
                    + ": координатор в DF не найден. Попробую позже.");
            return;
        }

        round++;
        int a = (round % 2 == 1) ? 1 : 101;
        int b = (round % 2 == 1) ? 100 : 200;

        Round r = new Round(round, "customer-" + round + "-" + System.currentTimeMillis(),
                coordinator, a, b, sumRange(a, b), System.currentTimeMillis());
        currentRound = r;

        ACLMessage cfp = new ACLMessage(ACLMessage.CFP);
        cfp.addReceiver(coordinator);
        cfp.setLanguage("sum");
        cfp.setProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET);
        cfp.setConversationId(r.convId);
        cfp.setContent(a + "," + b);
        send(cfp);

        logger.log(Logger.INFO, "Раунд " + round + ": заказчик нашел в DF координатора "
                + coordinator.getLocalName() + " и отправил CFP " + a + "," + b
                + " (ID: " + r.convId + ")");
    }

    private AID findCoordinator() {
        DFAgentDescription template = new DFAgentDescription();
        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-coordinator");
        template.addServices(sd);

        try {
            DFAgentDescription[] result = DFService.search(this, template);
            if (result.length > 0) {
                return result[0].getName();
            }
        } catch (FIPAException e) {
            logger.log(Logger.WARNING, "Ошибка поиска координатора в DF: " + e.getMessage());
        }

        return null;
    }

    private class MyBehaviour extends CyclicBehaviour {
        public void action() {
            ACLMessage msg = receive();
            if (msg == null) {
                block();
                return;
            }

            int performative = msg.getPerformative();
            String sender = msg.getSender().getLocalName();
            String convId = msg.getConversationId();
            String content = msg.getContent();

            logger.log(Logger.INFO, "Заказчик получил " + ACLMessage.getPerformative(performative)
                    + " от " + sender + " (ID: " + convId + "): " + content);

            if (performative == ACLMessage.PROPOSE) {
                handlePropose(msg);
            } else if (performative == ACLMessage.INFORM) {
                handleInform(msg);
            } else if (performative == ACLMessage.REFUSE) {
                logger.log(Logger.WARNING, "Заказчик получил REFUSE от " + sender
                        + " (ID: " + convId + "): " + content);
            } else if (performative == ACLMessage.FAILURE) {
                logger.log(Logger.WARNING, "Заказчик получил FAILURE от " + sender
                        + " (ID: " + convId + "): " + content);
            }
        }
    }

    private void handlePropose(ACLMessage msg) {
        Round r = findRound(msg.getConversationId());
        if (r == null) {
            return;
        }

        if (r.accepted) {
            sendReject(msg, "Контракт уже заключен");
            return;
        }

        r.accepted = true;

        ACLMessage accept = msg.createReply();
        accept.setPerformative(ACLMessage.ACCEPT_PROPOSAL);
        accept.setProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET);
        accept.setContent("Принято: " + r.a + "," + r.b);
        send(accept);

        logger.log(Logger.INFO, "Раунд " + r.number + ": заказчик принял предложение координатора "
                + msg.getSender().getLocalName());
    }

    private void handleInform(ACLMessage msg) {
        Round r = findRound(msg.getConversationId());
        if (r == null) {
            logger.log(Logger.WARNING, "Получен INFORM с неизвестным ConversationId: "
                    + msg.getConversationId());
            return;
        }

        long elapsed = System.currentTimeMillis() - r.startTime;
        long actual;

        try {
            actual = Long.parseLong(msg.getContent());
        } catch (Exception e) {
            logger.log(Logger.WARNING, "Не удалось разобрать INFORM: " + msg.getContent());
            return;
        }

        boolean ok = actual == r.expected;

        logger.log(Logger.INFO, "Раунд " + r.number + ": INFORM от "
                + msg.getSender().getLocalName() + " за " + elapsed + " мс. Получено: "
                + actual + ", ожидалось: " + r.expected
                + (ok ? " (OK)" : " (ОШИБКА)"));
    }

    private void sendReject(ACLMessage proposal, String reason) {
        ACLMessage reject = proposal.createReply();
        reject.setPerformative(ACLMessage.REJECT_PROPOSAL);
        reject.setProtocol(FIPANames.InteractionProtocol.FIPA_CONTRACT_NET);
        reject.setContent(reason);
        send(reject);
    }

    private Round findRound(String conversationId) {
        if (currentRound != null && currentRound.convId.equals(conversationId)) {
            return currentRound;
        }
        return null;
    }

    private long sumRange(int a, int b) {
        long sum = 0;
        for (int i = a; i <= b; i++) {
            sum += i;
        }
        return sum;
    }

    private class Round {
        final int number;
        final String convId;
        final AID coordinator;
        final int a;
        final int b;
        final long expected;
        final long startTime;
        boolean accepted = false;

        Round(int number, String convId, AID coordinator, int a, int b, long expected, long startTime) {
            this.number = number;
            this.convId = convId;
            this.coordinator = coordinator;
            this.a = a;
            this.b = b;
            this.expected = expected;
            this.startTime = startTime;
        }
    }
}
