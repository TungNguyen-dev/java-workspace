package tungnn.tutor.java.spring.agent;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.agent.Agent;
import org.springframework.ai.agent.ExecutionContext;
import org.springframework.ai.agent.InteractionRequiredException;
import org.springframework.ai.agent.chatclient.ChatClientAgent;
import org.springframework.ai.agent.checkpoint.CheckpointFeature;
import org.springframework.ai.agent.checkpoint.CheckpointStore;
import org.springframework.ai.agent.graph.GraphAgent;
import org.springframework.ai.agent.graph.builtins.AgentNodes;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.graph.Graph;
import org.springframework.ai.graph.Node;
import org.springframework.core.ParameterizedTypeReference;

public class AdoptionGraph {

    private static final ParameterizedTypeReference<String> ANSWER = new ParameterizedTypeReference<>() {};

    private static final String MATCH_PROMPT = """
        You help people adopt a dog. Call searchDogs to see the dogs that can be adopted,
        then pick exactly one of them. Answer with its id and a one sentence reason.
        Never invent a dog or an id.
        """;

    private static final String BOOKING_PROMPT = """
        You schedule the pickup of an adopted dog. Call bookPickup exactly once.
        Take the date and the adopter name from the request. Without a date use tomorrow,
        without a name use "Unknown". Today is %s.
        """;

    record MatchTask(String request, List<String> notes, int attempt) {

        String toPrompt() {
            var prompt = new StringBuilder("Adoption request: ").append(request);
            notes.forEach(note -> prompt.append('\n').append(note));
            return prompt.toString();
        }

        MatchTask with(String note, int nextAttempt) {
            var all = new ArrayList<>(notes);
            all.add(note);
            return new MatchTask(request, List.copyOf(all), nextAttempt);
        }
    }

    record Proposal(MatchTask task, Integer dogId, String reason, boolean available) {}

    record Review(Proposal proposal, String answer) {

        boolean accepted() {
            return answer.strip().equalsIgnoreCase("ok");
        }
    }

    private final ChatModel chatModel;
    private final DogRepository dogs;
    private final int maxMatchAttempts;

    public AdoptionGraph(ChatModel chatModel, DogRepository dogs, int maxMatchAttempts) {
        this.chatModel = chatModel;
        this.dogs = dogs;
        this.maxMatchAttempts = maxMatchAttempts;
    }

    public Agent<AdoptionRequest, PickupConfirmation> agent(CheckpointStore checkpointStore) {
        return GraphAgent.builder(graph())
                .name("adoption")
                .enable(new CheckpointFeature(checkpointStore))
                .build();
    }

    private Graph<AdoptionRequest, PickupConfirmation> graph() {
        var matchDog = matchDog();
        var guardrail = guardrail();
        var rejectDog = rejectDog();
        var refine = refine();
        var revise = revise();
        var schedulePickup = schedulePickup();
        return Graph.builder()
                .inputType(AdoptionRequest.class)
                .outputType(PickupConfirmation.class)
                .build(graph -> graph.transformingEdge(
                                graph.start, matchDog, request -> new MatchTask(request.text(), List.of(), 1))
                        .edge(matchDog, guardrail)
                        .conditionalEdge(guardrail, refine, Proposal::available)
                        .edge(guardrail, rejectDog)
                        .edge(rejectDog, matchDog)
                        .conditionalEdge(refine, schedulePickup, Review::accepted)
                        .edge(refine, revise)
                        .edge(revise, matchDog)
                        .edge(schedulePickup, graph.end));
    }

    private Node<MatchTask, Proposal> matchDog() {
        Agent<MatchTask, DogMatch> matcher = ChatClientAgent.builder(ChatClient.builder(chatModel)
                        .defaultSystem(MATCH_PROMPT)
                        .defaultTools(new DogSearchTools(dogs))
                        .build())
                .inputType(MatchTask.class, MatchTask::toPrompt)
                .outputType(DogMatch.class)
                .build();
        return AgentNodes.builder("matchDog")
                .inputType(MatchTask.class)
                .outputType(Proposal.class)
                .action((task, context) -> {
                    discardStaleAnswer(context);
                    var match = matcher.result(task).output();
                    return new Proposal(task, match.dogId(), match.reason(), false);
                })
                .build();
    }

    // the verdict is stored in the output, so a resumed run takes the same branch even if the data has changed
    private Node<Proposal, Proposal> guardrail() {
        return AgentNodes.builder("guardrail")
                .inputType(Proposal.class)
                .outputType(Proposal.class)
                .action((proposal, context) -> {
                    discardStaleAnswer(context);
                    var available = proposal.dogId() != null
                            && dogs.findAvailable(proposal.dogId()).isPresent();
                    return new Proposal(proposal.task(), proposal.dogId(), proposal.reason(), available);
                })
                .build();
    }

    private Node<Proposal, MatchTask> rejectDog() {
        return AgentNodes.builder("rejectDog")
                .inputType(Proposal.class)
                .outputType(MatchTask.class)
                .action((proposal, context) -> {
                    discardStaleAnswer(context);
                    var attempt = proposal.task().attempt();
                    if (attempt >= maxMatchAttempts) {
                        throw new AdoptionException("No available dog was matched after " + attempt + " attempts");
                    }
                    return proposal.task()
                            .with(
                                    "There is no adoptable dog with id " + proposal.dogId() + ". Pick another one.",
                                    attempt + 1);
                })
                .build();
    }

    private Node<Proposal, Review> refine() {
        return AgentNodes.builder("refine")
                .inputType(Proposal.class)
                .outputType(Review.class)
                .action((proposal, context) -> {
                    var answer = context.consumeResumeValue(ANSWER);
                    if (answer == null) {
                        throw new InteractionRequiredException(
                                question(proposal), context.getRunId(), context.getPath() + "refine");
                    }
                    return new Review(proposal, answer);
                })
                .build();
    }

    private Node<Review, MatchTask> revise() {
        return AgentNodes.builder("revise")
                .inputType(Review.class)
                .outputType(MatchTask.class)
                .action((review, context) -> {
                    discardStaleAnswer(context);
                    var proposal = review.proposal();
                    return proposal.task()
                            .with(
                                    "The dog with id %d was suggested. The adopter answered: %s"
                                            .formatted(proposal.dogId(), review.answer()),
                                    1);
                })
                .build();
    }

    private Node<Review, PickupConfirmation> schedulePickup() {
        return AgentNodes.builder("schedulePickup")
                .inputType(Review.class)
                .outputType(PickupConfirmation.class)
                .action((review, context) -> {
                    discardStaleAnswer(context);
                    var tools = new BookingTools(
                            dogs, review.proposal().dogId(), context.getRunId().runId());
                    var scheduler = ChatClientAgent.builder(ChatClient.builder(chatModel)
                                    .defaultSystem(BOOKING_PROMPT.formatted(LocalDate.now()))
                                    .defaultTools(tools)
                                    .build())
                            .outputType(PickupConfirmation.class)
                            .build();
                    scheduler.result(
                            "Adoption request: " + review.proposal().task().request());
                    // the model's own summary is not trusted, only what was written to the database
                    return tools.booked().orElseThrow(() -> new AdoptionException("The pickup could not be booked"));
                })
                .build();
    }

    private String question(Proposal proposal) {
        var dog = dogs.findAvailable(proposal.dogId())
                .orElseThrow(() -> new AdoptionException("The suggested dog is no longer available"));
        return "How about %s (%s, %d years old, %s shelter)? %s Reply \"ok\" to book, or say what you would change."
                .formatted(dog.name(), dog.breed(), dog.age(), dog.shelter(), proposal.reason());
    }

    // A run retried after a failure resumes past refine; its answer must not approve a dog suggested later.
    private static void discardStaleAnswer(ExecutionContext context) {
        context.consumeResumeValue(ANSWER);
    }
}
