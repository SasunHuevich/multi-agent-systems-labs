import jade.core.ContainerID;
import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;

import java.util.ArrayList;
import java.util.List;

public class Main {
    private static final String MAIN_HOST = "127.0.0.1";
    private static final String MAIN_PORT = "1099";
    private static final String AGENT_CONTAINER_NAME = "AgentContainer";
    private static final int MIGRATION_DELAY_SECONDS = 15;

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

            List<AgentController> controllers = new ArrayList<>();

            String[] calcNames = {"calc1", "calc2", "calc3"};
            for (String name : calcNames) {
                AgentController calc = mainContainer.createNewAgent(name, "Task1iCalculatorAgent", new Object[0]);
                calc.start();
                controllers.add(calc);
            }

            AgentController coordinator1 = mainContainer.createNewAgent("coordinator1", "Task1iCoordinatorAgent", new Object[0]);
            coordinator1.start();
            controllers.add(coordinator1);

            AgentController coordinator2 = mainContainer.createNewAgent("coordinator2", "Task1iCoordinatorAgent", new Object[0]);
            coordinator2.start();
            controllers.add(coordinator2);

            System.out.println("Все агенты запущены в Main-Container.");

            // Пауза, чтобы успеть увидеть агентов в главном контейнере
            Thread.sleep(MIGRATION_DELAY_SECONDS * 1000L);

            ContainerID destination = new ContainerID(AGENT_CONTAINER_NAME, null);

            for (AgentController controller : controllers) {
                try {
                    controller.move(destination);
                    System.out.println("Агент мигрировал в " + AGENT_CONTAINER_NAME + ".");
                } catch (Exception e) {
                    System.out.println("Ошибка миграции агента: " + e.getMessage());
                }
            }

            System.out.println("Миграция завершена. Рабочие агенты теперь в '" + AGENT_CONTAINER_NAME + "'.");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
