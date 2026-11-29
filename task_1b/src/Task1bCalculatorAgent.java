import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class Task1bCalculatorAgent extends Agent {
    private Logger logger;

    protected void setup() {
        logger = Logger.getMyLogger(getLocalName());
        logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " запущен.");

        DFAgentDescription dfd = new DFAgentDescription();
        dfd.setName(getAID());
        
        ServiceDescription sd = new ServiceDescription();
        sd.setType("sum-calculator");
        sd.setName(getLocalName());
        
        dfd.addServices(sd);
        
        try {
            DFService.register(this, dfd);
            logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " зарегистрирован в DF.");
        } catch (FIPAException e) {
            logger.log(Logger.SEVERE, "Ошибка регистрации в DF: " + e.getMessage());
            doDelete();
        }

        addBehaviour(new MyBehaviour());
    }

    private class MyBehaviour extends CyclicBehaviour {
        public void action() {
            ACLMessage msg = receive();
            if (msg != null) {
                if (msg.getPerformative() == ACLMessage.REQUEST && "sum".equals(msg.getLanguage())) {
                    String content = msg.getContent();
                    try {
                        String[] parts = content.split(",");
                        int a = Integer.parseInt(parts[0].trim());
                        int b = Integer.parseInt(parts[1].trim());
                        int sum = 0;
                        for (int i = a; i <= b; i++) {
                            sum += i;
                        }
                        logger.log(Logger.INFO, "Вычислил сумму от " + a + " до " + b + " = " + sum);

                        ACLMessage reply = msg.createReply();
                        reply.setPerformative(ACLMessage.CONFIRM);
                        reply.setContent(String.valueOf(sum));
                        send(reply);
                    } catch (Exception e) {
                        logger.log(Logger.WARNING, "Ошибка парсинга сообщения: " + content);
                        ACLMessage reply = msg.createReply();
                        reply.setPerformative(ACLMessage.FAILURE);
                        reply.setContent("Ошибка формата данных");
                        send(reply);
                    }
                }
            } else {
                block();
            }
        }
    }

    protected void takeDown() {
        try {
            DFService.deregister(this);
            logger.log(Logger.INFO, "Вычислитель " + getLocalName() + " удален из DF.");
        } catch (FIPAException e) {
            e.printStackTrace();
        }
    }
}