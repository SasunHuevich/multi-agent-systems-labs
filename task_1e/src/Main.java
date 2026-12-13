import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

public class Main {
    private static final String MAIN_HOST = "127.0.0.1";
    private static final String MAIN_PORT = "1099";
    private static final String AGENT_CONTAINER_NAME = "AgentContainer";

    public static void main(String[] args) {
        try {
            Runtime rt = Runtime.instance();

            Profile mainProfile = new ProfileImpl();
            mainProfile.setParameter(Profile.GUI, "true");
            AgentContainer mainContainer = rt.createMainContainer(mainProfile);

            System.out.println("Главный контейнер запущен.");

            Profile agentProfile = new ProfileImpl();
            agentProfile.setParameter(Profile.MAIN_HOST, MAIN_HOST);
            agentProfile.setParameter(Profile.MAIN_PORT, MAIN_PORT);
            agentProfile.setParameter(Profile.CONTAINER_NAME, AGENT_CONTAINER_NAME);

            AgentContainer agentContainer = rt.createAgentContainer(agentProfile);

            System.out.println("Контейнер агентов '" + AGENT_CONTAINER_NAME + "' подключен к главному.");

            String[] calcNames = {"calc1", "calc2", "calc3"};
            for (String name : calcNames) {
                AgentController calc = agentContainer.createNewAgent(name, "Task1eCalculatorAgent", new Object[0]);
                calc.start();
            }

            AgentController coordinator1 = agentContainer.createNewAgent("coordinator1", "Task1eCoordinatorAgent", new Object[0]);
            coordinator1.start();

            AgentController coordinator2 = agentContainer.createNewAgent("coordinator2", "Task1eCoordinatorAgent", new Object[0]);
            coordinator2.start();

            System.out.println("Вычислители и координаторы запущены в контейнере '" + AGENT_CONTAINER_NAME + "'.");
            System.out.println("Главный контейнер содержит только RMA, AMS и DF.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
