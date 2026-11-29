import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class Task0Agent extends Agent {
    protected void setup() {
        addBehaviour(new MyBehaviour());
    }

    private class MyBehaviour extends CyclicBehaviour {
        private Logger logger;

        public void onStart() {
            logger = Logger.getMyLogger("Task0AgentLogger");
            logger.log(Logger.INFO, "Я родился! Меня зовут " + myAgent.getLocalName());

        }

        public void action() {
            ACLMessage msg = myAgent.receive();

            if (msg != null) {
                String performative = ACLMessage.getPerformative(msg.getPerformative());
                String sender = msg.getSender().getLocalName();
                String content = msg.getContent();

                logger.log(Logger.INFO, "Получено сообщение:");
                logger.log(Logger.INFO, "  Акт: " + performative);
                logger.log(Logger.INFO, "  Отправитель: " + sender);
                logger.log(Logger.INFO, "  Содержимое: " + content);
            } else {
                block();
            }
        }

    }
}