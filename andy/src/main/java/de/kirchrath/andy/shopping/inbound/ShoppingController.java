package de.kirchrath.andy.shopping.inbound;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.kirchrath.andy.shopping.dto.ShoppingItemCreateDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemListDto;
import de.kirchrath.andy.shopping.dto.ShoppingItemUpdateDto;
import de.kirchrath.andy.shopping.services.ShoppingApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/** The shopping list of a tenant; every member may change it. The tenant in the path is checked by the platform (not a member: 404). */
@RestController
@RequestMapping("/t/{tenantId}/shopping-items")
@Tag(name = "Shopping")
public class ShoppingController {

    private static final String ID = "/{id}";

    private final ShoppingApplicationService applicationService;

    public ShoppingController(ShoppingApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "listShoppingItems",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public ShoppingItemListDto listItems(@PathVariable UUID tenantId) {
        return applicationService.listItems();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "addShoppingItem",
            responses = {
                @ApiResponse(responseCode = "201"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ShoppingItemDto addItem(@PathVariable UUID tenantId, @Valid @RequestBody ShoppingItemCreateDto create) {
        return applicationService.addItem(create.text(), create.quantity());
    }

    @PutMapping(path = ID, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "updateShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "400", content = @Content),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ShoppingItemDto updateItem(@PathVariable UUID tenantId, @PathVariable UUID id,
            @Valid @RequestBody ShoppingItemUpdateDto update) {
        return applicationService.updateItem(id, update);
    }

    @PostMapping(path = ID + "/check", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "checkShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ShoppingItemDto checkItem(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.checkItem(id);
    }

    @PostMapping(path = ID + "/uncheck", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "uncheckShoppingItem",
            responses = {
                @ApiResponse(responseCode = "200"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content),
                @ApiResponse(responseCode = "409", content = @Content)
            })
    public ShoppingItemDto uncheckItem(@PathVariable UUID tenantId, @PathVariable UUID id) {
        return applicationService.uncheckItem(id);
    }

    @DeleteMapping(ID)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteShoppingItem",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void deleteItem(@PathVariable UUID tenantId, @PathVariable UUID id) {
        applicationService.deleteItem(id);
    }

    @DeleteMapping("/checked")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "removeCheckedShoppingItems",
            responses = {
                @ApiResponse(responseCode = "204"),
                @ApiResponse(responseCode = "401", content = @Content),
                @ApiResponse(responseCode = "404", content = @Content)
            })
    public void removeChecked(@PathVariable UUID tenantId) {
        applicationService.removeChecked();
    }
}
