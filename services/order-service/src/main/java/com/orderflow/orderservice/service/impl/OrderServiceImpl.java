package com.orderflow.orderservice.service.impl;

import com.orderflow.orderservice.DTO.OrderItemRequestDTO;
import com.orderflow.orderservice.DTO.OrdersRequestDTO;
import com.orderflow.orderservice.DTO.OrdersResponseDTO;
import com.orderflow.orderservice.constants.OrderStatus;
import com.orderflow.orderservice.entity.Orders;
import com.orderflow.orderservice.mapper.OrdersResponseMapper;
import com.orderflow.orderservice.repository.OrdersRepository;
import com.orderflow.orderservice.service.OrderService;
import com.orderflow.orderservice.service.OrderSubmissionService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class OrderServiceImpl implements OrderService {

    private final OrdersRepository ordersRepository;
    private final OrdersResponseMapper ordersResponseMapper;
    private final OrderSubmissionService orderSubmissionService;

    public OrderServiceImpl(OrdersRepository ordersRepository, OrdersResponseMapper ordersResponseMapper,
                            OrderSubmissionService orderSubmissionService) {
        this.ordersRepository = ordersRepository;
        this.ordersResponseMapper = ordersResponseMapper;
        this.orderSubmissionService = orderSubmissionService;
    }

    @Override
    public OrdersResponseDTO createOrder(OrdersRequestDTO orderRequest, String idempotencyKey) {
        if (orderRequest == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order request is required");
        }
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 128) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid Idempotency-Key header is required");
        }
        if (orderRequest.getCustomerId() == null || orderRequest.getCustomerId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Customer ID is required");
        }
        if (orderRequest.getItems() == null || orderRequest.getItems().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one order item is required");
        }

        for (OrderItemRequestDTO itemRequest : orderRequest.getItems()) {
            if (itemRequest == null
                    || itemRequest.getProductId() == null || itemRequest.getProductId().isBlank()
                    || itemRequest.getProductName() == null || itemRequest.getProductName().isBlank()
                    || itemRequest.getQuantity() <= 0
                    || !Double.isFinite(itemRequest.getUnitPrice()) || itemRequest.getUnitPrice() < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order items require a product, positive quantity, and non-negative unit price");
            }
        }

        String normalizedKey = idempotencyKey.trim();
        String requestHash = hashRequest(orderRequest);
        var existing = ordersRepository.findByIdempotencyKey(normalizedKey);
        if (existing.isPresent()) {
            return existingResponse(existing.get(), requestHash);
        }

        try {
            return orderSubmissionService.submit(orderRequest, normalizedKey, requestHash);
        } catch (DataIntegrityViolationException exception) {
            return ordersRepository.findByIdempotencyKey(normalizedKey)
                    .map(order -> existingResponse(order, requestHash))
                    .orElseThrow(() -> exception);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrdersResponseDTO> retrieveAllOrders() {
        List<Orders> orders = ordersRepository.findAll();
        return orders.stream()
                .map(ordersResponseMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OrdersResponseDTO retrieveOrderById(String orderId) {
        UUID id;
        try {
            id = UUID.fromString(orderId);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Order ID must be a valid UUID", exception);
        }

        Orders order = ordersRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        return ordersResponseMapper.toDTO(order);
    }

    private OrdersResponseDTO existingResponse(Orders order, String requestHash) {
        if (!order.getRequestHash().equals(requestHash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Idempotency-Key was already used with a different order request");
        }
        return ordersResponseMapper.toDTO(order);
    }

    private String hashRequest(OrdersRequestDTO request) {
        String canonical = request.getCustomerId().trim() + "\n" + request.getItems().stream()
                .map(item -> item.getProductId().trim() + "|" + item.getProductName().trim() + "|"
                        + item.getQuantity() + "|" + java.math.BigDecimal.valueOf(item.getUnitPrice()).stripTrailingZeros().toPlainString())
                .sorted()
                .collect(Collectors.joining("\n"));
        try {
            return java.util.HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime", exception);
        }
    }
}
