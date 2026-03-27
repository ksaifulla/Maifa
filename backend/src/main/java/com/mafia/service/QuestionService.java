package com.mafia.service;

import com.mafia.model.Question;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

@Service
public class QuestionService {
    
    private final List<Question> questionPool = new java.util.ArrayList<>();
    private final Random random = new Random();
    private int currentIndex = 0;
    
    @PostConstruct
    public void initQuestions() {
        questionPool.addAll(Arrays.asList(
            Question.builder()
                .townPrompt("Name a popular social media platform.")
                .mafiaPrompt("Name a messaging app.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Describe your perfect weekend.")
                .mafiaPrompt("Describe your worst nightmare weekend.")
                .category("PatternC")
                .build(),
            Question.builder()
                .townPrompt("Name a breakfast food.")
                .mafiaPrompt("Name a dessert.")
                .category("PatternB")
                .build(),
            Question.builder()
                .townPrompt("Name a popular movie genre.")
                .mafiaPrompt("Name a type of TV show.")
                .category("PatternB")
                .build(),
            Question.builder()
                .townPrompt("Name a way to stay healthy.")
                .mafiaPrompt("Name something people do to relax.")
                .category("PatternB")
                .build(),
            Question.builder()
                .townPrompt("Name a domestic animal.")
                .mafiaPrompt("Name a farm animal.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a type of music you enjoy.")
                .mafiaPrompt("Name a genre you hate.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a popular vacation destination.")
                .mafiaPrompt("Name a place you'd never visit.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a skill you'd like to learn.")
                .mafiaPrompt("Name something you're terrible at.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a hot beverage.")
                .mafiaPrompt("Name a cold drink.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Describe your ideal job.")
                .mafiaPrompt("Describe your worst job.")
                .category("PatternC")
                .build(),
            Question.builder()
                .townPrompt("Name a quality in a friend.")
                .mafiaPrompt("Name a dealbreaker in a relationship.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name something you'd bring to a picnic.")
                .mafiaPrompt("Name something you'd bring to a party.")
                .category("PatternB")
                .build(),
            Question.builder()
                .townPrompt("Describe your dream house.")
                .mafiaPrompt("Describe a place you'd hate to live.")
                .category("PatternC")
                .build(),
            Question.builder()
                .townPrompt("Name a fast food chain.")
                .mafiaPrompt("Name a restaurant you'd avoid.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a quality leader.")
                .mafiaPrompt("Name a trait of a bad boss.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name something you collect.")
                .mafiaPrompt("Name something you'd never buy.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a popular app.")
                .mafiaPrompt("Name an app you deleted.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Describe a perfect date.")
                .mafiaPrompt("Describe your worst date ever.")
                .category("PatternC")
                .build(),
            Question.builder()
                .townPrompt("Name a rainy day activity.")
                .mafiaPrompt("Name something boring to do.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a sport you enjoy watching.")
                .mafiaPrompt("Name a sport you'd never play.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Describe your favorite season.")
                .mafiaPrompt("Describe your least favorite weather.")
                .category("PatternC")
                .build(),
            Question.builder()
                .townPrompt("Name a superpower you'd want.")
                .mafiaPrompt("Name a power that would be useless.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name a clothing brand you like.")
                .mafiaPrompt("Name a fashion trend you hate.")
                .category("PatternA")
                .build(),
            Question.builder()
                .townPrompt("Name something that makes you happy.")
                .mafiaPrompt("Name something that ruins your day.")
                .category("PatternA")
                .build()
        ));
        Collections.shuffle(questionPool);
    }
    
    public Question getNextQuestion() {
        if (currentIndex >= questionPool.size()) {
            currentIndex = 0;
            Collections.shuffle(questionPool);
        }
        return questionPool.get(currentIndex++);
    }
    
    public String getPromptForRole(Question question, boolean isMafia) {
        return isMafia ? question.getMafiaPrompt() : question.getTownPrompt();
    }
}
